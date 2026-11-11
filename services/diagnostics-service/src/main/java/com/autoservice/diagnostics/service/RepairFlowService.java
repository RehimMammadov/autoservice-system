package com.autoservice.diagnostics.service;

import com.autoservice.common.command.ConsumePartsCommand;
import com.autoservice.common.command.ReleasePartsCommand;
import com.autoservice.common.command.ReleaseReason;
import com.autoservice.common.command.ReservePartsCommand;
import com.autoservice.common.event.parts.PartLine;
import com.autoservice.common.event.repair.EstimateApprovedEvent;
import com.autoservice.common.event.repair.RepairCompletedEvent;
import com.autoservice.common.event.repair.RepairStartedEvent;
import com.autoservice.common.messaging.MessageHeaders;
import com.autoservice.common.model.FaultPriority;
import com.autoservice.diagnostics.dto.request.ApprovalRequest;
import com.autoservice.diagnostics.dto.request.FaultDecisionRequest;
import com.autoservice.diagnostics.dto.request.RepairStatusRequest;
import com.autoservice.diagnostics.dto.response.InspectionResponse;
import com.autoservice.diagnostics.entity.Fault;
import com.autoservice.diagnostics.entity.FaultPart;
import com.autoservice.diagnostics.entity.Inspection;
import com.autoservice.diagnostics.exception.BusinessRuleException;
import com.autoservice.diagnostics.exception.ConflictException;
import com.autoservice.diagnostics.exception.NotFoundException;
import com.autoservice.diagnostics.mapper.InspectionMapper;
import com.autoservice.diagnostics.model.InspectionStatus;
import com.autoservice.diagnostics.model.PartsStatus;
import com.autoservice.diagnostics.repository.InspectionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RepairFlowService {

    private static final BigDecimal SECONDS_PER_HOUR = BigDecimal.valueOf(3600);

    private final InspectionRepository inspectionRepository;
    private final InspectionMapper inspectionMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final PartsStatusEvaluator partsStatusEvaluator;
    private final BillingNotifier billingNotifier;

    @Transactional
    public InspectionResponse decide(Long visitId, ApprovalRequest request) {
        Inspection inspection = getForUpdate(visitId);
        if (inspection.getStatus() != InspectionStatus.COMPLETED) {
            throw new ConflictException("Inspection for visit " + visitId + " is " + inspection.getStatus()
                    + ", client decision is accepted only once, after the inspection is COMPLETED");
        }
        if (!inspection.hasPendingFaults()) {
            throw new ConflictException("Inspection for visit " + visitId + " has no faults waiting for a decision");
        }
        Map<Long, Boolean> decisions = toDecisionMap(request.decisions());
        requireDecisionForEveryFault(inspection, decisions);
        applyDecisions(inspection, decisions);
        return inspectionMapper.toResponse(inspection);
    }

    @Transactional
    public void approveOrderedWorks(Inspection inspection) {
        applyDecisions(inspection, Map.of());
    }

    private void applyDecisions(Inspection inspection, Map<Long, Boolean> decisions) {
        Long visitId = inspection.getVisitId();
        Instant now = Instant.now();
        inspection.getFaults().stream()
                .filter(fault -> !fault.isOrdered())
                .forEach(fault -> fault.decide(decisions.get(fault.getId()), now));

        List<Fault> approved = inspection.getApprovedFaults();
        List<Fault> rejected = inspection.getRejectedFaults();
        BigDecimal approvedHours = inspection.getApprovedLaborHours();
        Instant estimatedCompletion = approved.isEmpty() ? null : now.plus(laborDuration(approvedHours));

        List<PartLine> approvedParts = parts(approved);
        List<PartLine> rejectedParts = parts(rejected);
        boolean partsOnHold = inspection.getPartsStatus() != null
                && inspection.getPartsStatus() != PartsStatus.NOT_REQUIRED;
        inspection.setStatus(approved.isEmpty() ? InspectionStatus.REJECTED : InspectionStatus.APPROVED);
        inspection.setApprovedAt(now);
        inspection.setEstimatedCompletionAt(estimatedCompletion);
        if (partsOnHold && !rejectedParts.isEmpty()) {
            eventPublisher.publishEvent(ReleasePartsCommand.of(correlationId(), visitId, rejectedParts,
                    ReleaseReason.CLIENT_REJECTED));
            log.info("Compensation for visit {}: rejected parts {} go back to stock", visitId,
                    rejectedParts.stream().map(PartLine::partNumber).toList());
        }
        if (!partsOnHold && !approvedParts.isEmpty()) {
            eventPublisher.publishEvent(ReservePartsCommand.of(correlationId(), visitId, inspection.getId(),
                    approvedParts));
        }
        inspection.setPartsStatus(approved.isEmpty() ? null
                : partsOnHold ? partsStatusEvaluator.evaluate(inspection)
                : approvedParts.isEmpty() ? PartsStatus.NOT_REQUIRED : PartsStatus.PENDING);
        rejected.stream()
                .filter(fault -> fault.getPriority() == FaultPriority.CRITICAL)
                .forEach(fault -> log.warn("Client rejected CRITICAL fault {} \"{}\" for visit {}",
                        fault.getId(), fault.getTitle(), visitId));
        log.info("Client decision for visit {}: approved {} fault(s) ({} h), rejected {} fault(s), inspection {}",
                visitId, approved.size(), approvedHours, rejected.size(), inspection.getStatus());

        eventPublisher.publishEvent(EstimateApprovedEvent.of(
                correlationId(),
                visitId,
                inspection.getId(),
                ids(approved),
                ids(rejected),
                approvedParts,
                rejectedParts,
                approvedHours,
                estimatedCompletion));
        billingNotifier.sendEstimateIfReady(inspection);
    }

    @Transactional
    public InspectionResponse changeStatus(Long visitId, RepairStatusRequest request) {
        Inspection inspection = getForUpdate(visitId);
        switch (request.status()) {
            case IN_REPAIR -> startRepair(inspection);
            case REPAIRED -> completeRepair(inspection);
        }
        return inspectionMapper.toResponse(inspection);
    }

    private void startRepair(Inspection inspection) {
        requireStatus(inspection, InspectionStatus.APPROVED, "start repair");
        PartsStatus partsStatus = inspection.getPartsStatus();
        if (partsStatus != null && !partsStatus.allowsRepair()) {
            throw new ConflictException("Cannot start repair for visit " + inspection.getVisitId()
                    + ": parts are " + partsStatus + ", repair needs them RESERVED");
        }
        Instant now = Instant.now();
        Instant estimatedCompletion = now.plus(laborDuration(inspection.getApprovedLaborHours()));
        inspection.setStatus(InspectionStatus.IN_REPAIR);
        inspection.setRepairStartedAt(now);
        inspection.setEstimatedCompletionAt(estimatedCompletion);
        log.info("Repair started for visit {} ({}), estimated completion {}",
                inspection.getVisitId(), inspection.getPlateNumber(), estimatedCompletion);
        eventPublisher.publishEvent(RepairStartedEvent.of(
                correlationId(), inspection.getVisitId(), inspection.getInspector().getId(), estimatedCompletion));
    }

    private void completeRepair(Inspection inspection) {
        requireStatus(inspection, InspectionStatus.IN_REPAIR, "complete repair");
        inspection.setStatus(InspectionStatus.REPAIRED);
        inspection.setRepairCompletedAt(Instant.now());
        log.info("Repair completed for visit {} ({})", inspection.getVisitId(), inspection.getPlateNumber());
        if (inspection.getPartsStatus() == PartsStatus.RESERVED) {
            eventPublisher.publishEvent(ConsumePartsCommand.of(correlationId(), inspection.getVisitId()));
        }
        billingNotifier.sendInvoice(inspection);
        eventPublisher.publishEvent(RepairCompletedEvent.of(
                correlationId(), inspection.getVisitId(), inspection.getInspector().getId()));
    }

    private void requireStatus(Inspection inspection, InspectionStatus expected, String action) {
        if (inspection.getStatus() != expected) {
            throw new ConflictException("Cannot " + action + " for visit " + inspection.getVisitId()
                    + ": inspection is " + inspection.getStatus() + ", expected " + expected);
        }
    }

    private Map<Long, Boolean> toDecisionMap(List<FaultDecisionRequest> decisions) {
        Map<Long, Boolean> map = new LinkedHashMap<>();
        for (FaultDecisionRequest decision : decisions) {
            if (map.put(decision.faultId(), decision.approved()) != null) {
                throw new BusinessRuleException("Fault " + decision.faultId() + " has more than one decision");
            }
        }
        return map;
    }

    private void requireDecisionForEveryFault(Inspection inspection, Map<Long, Boolean> decisions) {
        Set<Long> ordered = inspection.getFaults().stream()
                .filter(Fault::isOrdered)
                .map(Fault::getId)
                .collect(Collectors.toCollection(TreeSet::new));
        Set<Long> preApproved = new TreeSet<>(decisions.keySet());
        preApproved.retainAll(ordered);
        if (!preApproved.isEmpty()) {
            throw new BusinessRuleException("Faults " + preApproved + " were ordered by the client at reception"
                    + " and are already approved");
        }
        Set<Long> faultIds = inspection.getFaults().stream()
                .filter(fault -> !fault.isOrdered())
                .map(Fault::getId)
                .collect(Collectors.toCollection(TreeSet::new));
        Set<Long> unknown = new TreeSet<>(decisions.keySet());
        unknown.removeAll(faultIds);
        if (!unknown.isEmpty()) {
            throw new BusinessRuleException("Faults " + unknown + " do not belong to the inspection of visit "
                    + inspection.getVisitId());
        }
        Set<Long> missing = new TreeSet<>(faultIds);
        missing.removeAll(decisions.keySet());
        if (!missing.isEmpty()) {
            throw new BusinessRuleException("Decision is required for every fault, missing: " + missing);
        }
    }

    private Duration laborDuration(BigDecimal hours) {
        return Duration.ofSeconds(hours.multiply(SECONDS_PER_HOUR).longValue());
    }

    private List<Long> ids(List<Fault> faults) {
        return faults.stream().map(Fault::getId).toList();
    }

    private List<PartLine> parts(List<Fault> faults) {
        return faults.stream()
                .flatMap(fault -> fault.getParts().stream())
                .collect(Collectors.toMap(FaultPart::getPartNumber, FaultPart::getQuantity, Integer::sum,
                        LinkedHashMap::new))
                .entrySet().stream()
                .map(entry -> new PartLine(entry.getKey(), entry.getValue()))
                .toList();
    }

    private Inspection getForUpdate(Long visitId) {
        return inspectionRepository.findForUpdateByVisitId(visitId)
                .orElseThrow(() -> new NotFoundException("Inspection for visit " + visitId + " not found"));
    }

    private String correlationId() {
        return MDC.get(MessageHeaders.MDC_CORRELATION_ID);
    }
}
