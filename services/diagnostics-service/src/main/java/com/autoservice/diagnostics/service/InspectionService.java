package com.autoservice.diagnostics.service;

import com.autoservice.common.command.ClosePartRequestsCommand;
import com.autoservice.common.command.ReleasePartsCommand;
import com.autoservice.common.command.ReleaseReason;
import com.autoservice.common.command.ReservePartsCommand;
import com.autoservice.common.event.parts.PartLine;
import com.autoservice.common.event.repair.DiagnosisCompletedEvent;
import com.autoservice.common.messaging.MessageHeaders;
import com.autoservice.common.model.FaultPriority;
import com.autoservice.common.model.PartGroup;
import com.autoservice.common.model.Specialization;
import com.autoservice.common.model.VisitType;
import com.autoservice.diagnostics.dto.request.CreateInspectionRequest;
import com.autoservice.diagnostics.dto.request.FaultPartRequest;
import com.autoservice.diagnostics.dto.request.FaultRequest;
import com.autoservice.diagnostics.dto.response.FaultResponse;
import com.autoservice.diagnostics.dto.response.InspectionResponse;
import com.autoservice.diagnostics.dto.response.InspectionSummaryResponse;
import com.autoservice.diagnostics.dto.response.VisitWorksResponse;
import com.autoservice.diagnostics.entity.Fault;
import com.autoservice.diagnostics.entity.FaultPart;
import com.autoservice.diagnostics.entity.Inspection;
import com.autoservice.diagnostics.entity.Mechanic;
import com.autoservice.diagnostics.entity.PlannedWork;
import com.autoservice.diagnostics.entity.ReceptionVisit;
import com.autoservice.diagnostics.exception.BusinessRuleException;
import com.autoservice.diagnostics.exception.ConflictException;
import com.autoservice.diagnostics.exception.NotFoundException;
import com.autoservice.diagnostics.mapper.FaultMapper;
import com.autoservice.diagnostics.mapper.InspectionMapper;
import com.autoservice.diagnostics.model.InspectionStatus;
import com.autoservice.diagnostics.model.PartsStatus;
import com.autoservice.diagnostics.repository.FaultRepository;
import com.autoservice.diagnostics.repository.InspectionRepository;
import com.autoservice.diagnostics.repository.ReceptionVisitRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class InspectionService {

    private static final int WARRANTY_DAYS = 30;
    private static final String NO_COMPLAINT = "Complaint not received from reception";
    private static final String SCHEDULED_SERVICE = "Scheduled service: ";
    private static final String ORDERED_DESCRIPTION = "Ordered by the client at reception";

    private static final Set<InspectionStatus> HOLDS_PARTS_WITHOUT_REPAIR =
            EnumSet.of(InspectionStatus.COMPLETED, InspectionStatus.APPROVED);

    private final InspectionRepository inspectionRepository;
    private final FaultRepository faultRepository;
    private final MechanicService mechanicService;
    private final InspectionMapper inspectionMapper;
    private final FaultMapper faultMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final PartsStatusEvaluator partsStatusEvaluator;
    private final BillingNotifier billingNotifier;
    private final ReceptionVisitRepository receptionVisitRepository;
    private final RepairFlowService repairFlowService;

    @Transactional
    public InspectionResponse create(CreateInspectionRequest request) {
        return startForVisit(request.visitId(), request.plateNumber(), request.complaint(), request.specialization())
                .map(inspectionMapper::toResponse)
                .orElseThrow(() -> new ConflictException("Inspection for visit " + request.visitId() + " already exists"));
    }

    @Transactional
    public Optional<Inspection> startForVisit(Long visitId, String plateNumber, String complaint,
                                              Specialization specialization) {
        if (inspectionRepository.existsByVisitId(visitId)) {
            return Optional.empty();
        }
        Optional<ReceptionVisit> visit = receptionVisitRepository.findById(visitId);
        List<PlannedWork> planned = visit.map(ReceptionVisit::getWorks).orElse(List.of());
        VisitType visitType = visit.map(ReceptionVisit::getVisitType).orElse(VisitType.REPAIR);
        Specialization inspectorSpecialization = specialization != null || planned.isEmpty()
                ? specialization : planned.getFirst().getCategory();
        Mechanic inspector = mechanicService.pickLeastLoaded(inspectorSpecialization);

        Inspection inspection = new Inspection();
        inspection.setVisitId(visitId);
        inspection.setPlateNumber(plateNumber.trim().toUpperCase(Locale.ROOT));
        inspection.setComplaint(complaintOf(complaint, planned));
        inspection.setClientComplaint(complaint != null && !complaint.isBlank());
        inspection.setVisitType(visitType);
        inspection.setStatus(InspectionStatus.IN_PROGRESS);
        inspection.setInspector(inspector);
        Instant now = Instant.now();
        planned.forEach(work -> inspection.addFault(orderedFault(work, now)));
        Inspection saved = inspectionRepository.save(inspection);

        log.info("Inspection {} started for {} visit {} ({}), inspector {}, {} work(s) ordered by the client",
                saved.getId(), visitType, saved.getVisitId(), saved.getPlateNumber(), inspector.getFullName(),
                planned.size());
        return Optional.of(saved);
    }

    private String complaintOf(String complaint, List<PlannedWork> planned) {
        if (complaint != null && !complaint.isBlank()) {
            return complaint.trim();
        }
        String works = planned.stream().map(PlannedWork::getTitle).collect(Collectors.joining(", "));
        String text = planned.isEmpty() ? NO_COMPLAINT : SCHEDULED_SERVICE + works;
        return text.length() > 500 ? text.substring(0, 497) + "..." : text;
    }

    private Fault orderedFault(PlannedWork work, Instant now) {
        Fault fault = new Fault();
        fault.setTitle(work.getTitle());
        fault.setDescription(ORDERED_DESCRIPTION);
        fault.setCategory(work.getCategory());
        fault.setPriority(FaultPriority.RECOMMENDED);
        fault.setLaborHours(work.getLaborHours());
        fault.setMechanic(mechanicService.pickLeastLoaded(work.getCategory()));
        fault.setOrdered(true);
        fault.setWorkCode(work.getCode());
        fault.decide(true, now);
        work.getParts().forEach(part -> fault.getParts().add(
                new FaultPart(part.getPartNumber(), part.getPartName(), part.getQuantity())));
        return fault;
    }

    @Transactional
    public void cancelForVisit(Long visitId, String reason) {
        inspectionRepository.findByVisitId(visitId)
                .filter(inspection -> !inspection.getStatus().isFinished())
                .ifPresentOrElse(inspection -> {
                    inspection.setStatus(InspectionStatus.CANCELLED);
                    log.info("Inspection {} cancelled because visit {} was cancelled: {}",
                            inspection.getId(), visitId, reason);
                }, () -> log.info("Visit {} cancelled, no open inspection to cancel", visitId));
    }

    @Transactional
    public void closeForVisit(Long visitId) {
        inspectionRepository.findByVisitId(visitId)
                .filter(inspection -> !inspection.getStatus().isFinished())
                .ifPresentOrElse(inspection -> {
                    if (HOLDS_PARTS_WITHOUT_REPAIR.contains(inspection.getStatus()) && holdsParts(inspection)) {
                        eventPublisher.publishEvent(ReleasePartsCommand.all(MDC.get(MessageHeaders.MDC_CORRELATION_ID),
                                visitId, ReleaseReason.VISIT_CLOSED_WITHOUT_REPAIR));
                        log.info("Car of visit {} leaves without repair, reserved parts go back to stock", visitId);
                    }
                    inspection.setStatus(InspectionStatus.CLOSED);
                    log.info("Inspection {} closed: car of visit {} was released", inspection.getId(), visitId);
                }, () -> log.info("Visit {} released, no open inspection to close", visitId));
    }

    private boolean holdsParts(Inspection inspection) {
        return inspection.getPartsStatus() != null && inspection.getPartsStatus() != PartsStatus.NOT_REQUIRED;
    }

    @Transactional(readOnly = true)
    public List<InspectionSummaryResponse> findAll(InspectionStatus status) {
        List<Inspection> inspections = status == null
                ? inspectionRepository.findAllByOrderByStartedAtDesc()
                : inspectionRepository.findByStatusOrderByStartedAtDesc(status);
        return inspectionMapper.toSummaries(inspections);
    }

    @Transactional(readOnly = true)
    public InspectionResponse findById(Long id) {
        return inspectionMapper.toResponse(get(id));
    }

    @Transactional(readOnly = true)
    public InspectionResponse findByVisit(Long visitId) {
        return inspectionMapper.toResponse(getByVisit(visitId));
    }

    @Transactional(readOnly = true)
    public List<FaultResponse> findFaultsByVisit(Long visitId) {
        return faultMapper.toResponses(getByVisit(visitId).getFaultsByPriority());
    }

    @Transactional(readOnly = true)
    public List<VisitWorksResponse> findWorksByVisits(List<Long> visitIds) {
        if (visitIds.isEmpty()) {
            return List.of();
        }
        return inspectionRepository.findByVisitIdIn(visitIds).stream()
                .map(inspection -> new VisitWorksResponse(inspection.getVisitId(), inspection.getId(),
                        inspection.getStatus(), inspection.getInspector().getFullName(),
                        faultMapper.toResponses(inspection.getFaultsByPriority())))
                .toList();
    }

    @Transactional
    public FaultResponse addFault(Long inspectionId, FaultRequest request) {
        Inspection inspection = get(inspectionId);
        requireInProgress(inspection);
        PartGroup group = request.partCategory() != null ? request.partCategory().group() : request.partGroup();
        Specialization specialization = group != null ? group.specialization() : request.category();
        if (specialization == null) {
            throw new BusinessRuleException("Choose the fault category");
        }
        Mechanic mechanic = mechanicService.pickLeastLoaded(specialization);

        Fault fault = new Fault();
        fault.setTitle(request.title().trim());
        fault.setDescription(request.description() == null ? null : request.description().trim());
        fault.setCategory(specialization);
        fault.setPartGroup(group);
        fault.setPartCategory(request.partCategory());
        fault.setPriority(request.priority());
        fault.setLaborHours(request.laborHours());
        fault.setMechanic(mechanic);
        fault.setWarrantyVisitId(warrantyVisit(inspection, specialization, request.title()).orElse(null));
        if (request.parts() != null) {
            request.parts().stream().map(faultMapper::toPart).forEach(fault.getParts()::add);
        }
        inspection.addFault(fault);
        fault = faultRepository.save(fault);

        log.info("Fault {} \"{}\" [{}] added to inspection {}, assigned to {} ({})",
                fault.getId(), fault.getTitle(), fault.getPriority(), inspectionId,
                mechanic.getFullName(), mechanic.getSpecialization());
        if (fault.getWarrantyVisitId() != null) {
            log.info("Fault \"{}\" on {} returned within {} days after visit {}: repair is covered by warranty",
                    fault.getTitle(), inspection.getPlateNumber(), WARRANTY_DAYS, fault.getWarrantyVisitId());
        }
        return faultMapper.toResponse(fault);
    }

    private Optional<Long> warrantyVisit(Inspection inspection, Specialization specialization, String title) {
        Instant since = Instant.now().minus(Duration.ofDays(WARRANTY_DAYS));
        return faultRepository.findWarrantyVisits(inspection.getPlateNumber(), inspection.getId(),
                        specialization, title.trim(), since)
                .stream()
                .findFirst();
    }

    @Transactional
    public FaultResponse addPart(Long inspectionId, Long faultId, FaultPartRequest request) {
        Inspection inspection = get(inspectionId);
        requireInProgress(inspection);
        Fault fault = inspection.getFaults().stream()
                .filter(candidate -> candidate.getId().equals(faultId))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Fault " + faultId + " not found in inspection " + inspectionId));
        String partNumber = request.partNumber().trim().toUpperCase(Locale.ROOT);
        fault.getParts().stream()
                .filter(part -> part.getPartNumber().equals(partNumber))
                .findFirst()
                .ifPresentOrElse(part -> part.setQuantity(part.getQuantity() + request.quantity()),
                        () -> fault.getParts().add(new FaultPart(partNumber, request.partName().trim(),
                                request.quantity())));
        log.info("Part {} x{} added to fault {} \"{}\" of inspection {}", partNumber, request.quantity(), faultId,
                fault.getTitle(), inspectionId);
        return faultMapper.toResponse(fault);
    }

    @Transactional
    public void removeFault(Long inspectionId, Long faultId) {
        Inspection inspection = get(inspectionId);
        requireInProgress(inspection);
        Fault fault = inspection.getFaults().stream()
                .filter(candidate -> candidate.getId().equals(faultId))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Fault " + faultId + " not found in inspection " + inspectionId));
        if (fault.isOrdered()) {
            throw new ConflictException("\"" + fault.getTitle() + "\" was ordered by the client at reception"
                    + " and cannot be removed from the inspection");
        }
        inspection.getFaults().remove(fault);
        log.info("Fault {} removed from inspection {}", faultId, inspectionId);
    }

    @Transactional
    public InspectionResponse complete(Long inspectionId) {
        Inspection inspection = get(inspectionId);
        requireInProgress(inspection);
        inspection.setStatus(InspectionStatus.COMPLETED);
        inspection.setCompletedAt(Instant.now());
        log.info("Inspection {} completed for visit {}: {} fault(s), {} labor hours",
                inspectionId, inspection.getVisitId(), inspection.getFaultCount(), inspection.getTotalLaborHours());

        eventPublisher.publishEvent(DiagnosisCompletedEvent.of(
                MDC.get(MessageHeaders.MDC_CORRELATION_ID),
                inspection.getVisitId(),
                inspection.getId(),
                inspection.getInspector().getId(),
                inspection.getFaultCount(),
                inspection.getTotalLaborHours()));

        List<PartLine> parts = partsStatusEvaluator.parts(inspection.getFaults());
        eventPublisher.publishEvent(ClosePartRequestsCommand.of(MDC.get(MessageHeaders.MDC_CORRELATION_ID),
                inspection.getVisitId(), inspection.getId(), parts.stream().map(PartLine::partNumber).toList()));
        if (parts.isEmpty()) {
            inspection.setPartsStatus(PartsStatus.NOT_REQUIRED);
        } else {
            inspection.setPartsStatus(PartsStatus.PENDING);
            eventPublisher.publishEvent(ReservePartsCommand.of(MDC.get(MessageHeaders.MDC_CORRELATION_ID),
                    inspection.getVisitId(), inspection.getId(), parts));
            log.info("Parts for visit {} put on hold until the client decides: {}", inspection.getVisitId(),
                    parts.stream().map(PartLine::partNumber).toList());
        }
        billingNotifier.sendEstimateIfReady(inspection);
        if (!inspection.getFaults().isEmpty() && !inspection.hasPendingFaults()) {
            log.info("Inspection {} has only works ordered by the client, the estimate is approved without asking",
                    inspectionId);
            repairFlowService.approveOrderedWorks(inspection);
        }
        return inspectionMapper.toResponse(inspection);
    }

    private void requireInProgress(Inspection inspection) {
        if (inspection.getStatus() != InspectionStatus.IN_PROGRESS) {
            throw new ConflictException("Inspection " + inspection.getId() + " is " + inspection.getStatus()
                    + ", faults can be changed only while it is IN_PROGRESS");
        }
    }

    private Inspection get(Long id) {
        return inspectionRepository.findWithDetailsById(id)
                .orElseThrow(() -> new NotFoundException("Inspection " + id + " not found"));
    }

    private Inspection getByVisit(Long visitId) {
        return inspectionRepository.findByVisitId(visitId)
                .orElseThrow(() -> new NotFoundException("Inspection for visit " + visitId + " not found"));
    }
}
