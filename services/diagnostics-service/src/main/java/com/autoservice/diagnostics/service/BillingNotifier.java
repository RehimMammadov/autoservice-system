package com.autoservice.diagnostics.service;

import com.autoservice.common.command.BillingDocumentCommand;
import com.autoservice.common.event.parts.PartLine;
import com.autoservice.common.event.repair.EstimateSentEvent;
import com.autoservice.common.messaging.MessageHeaders;
import com.autoservice.common.messaging.RabbitQueues;
import com.autoservice.diagnostics.entity.Fault;
import com.autoservice.diagnostics.entity.Inspection;
import com.autoservice.diagnostics.entity.ReceptionVisit;
import com.autoservice.diagnostics.entity.VisitPart;
import com.autoservice.diagnostics.messaging.BillingDispatch;
import com.autoservice.diagnostics.model.ApprovalStatus;
import com.autoservice.diagnostics.model.InspectionStatus;
import com.autoservice.diagnostics.model.PartsStatus;
import com.autoservice.diagnostics.repository.ReceptionVisitRepository;
import com.autoservice.diagnostics.repository.VisitPartRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class BillingNotifier {

    private static final Set<InspectionStatus> ESTIMATE_STAGES =
            EnumSet.of(InspectionStatus.COMPLETED, InspectionStatus.APPROVED, InspectionStatus.REJECTED);
    private static final Set<PartsStatus> PRICES_KNOWN =
            EnumSet.of(PartsStatus.NOT_REQUIRED, PartsStatus.RESERVED, PartsStatus.MISSING);

    private final ReceptionVisitRepository receptionVisitRepository;
    private final VisitPartRepository visitPartRepository;
    private final PartsStatusEvaluator partsStatusEvaluator;
    private final ApplicationEventPublisher eventPublisher;

    public void sendEstimateIfReady(Inspection inspection) {
        if (inspection.getEstimateSentAt() != null || inspection.getFaults().isEmpty()
                || !ESTIMATE_STAGES.contains(inspection.getStatus())
                || !PRICES_KNOWN.contains(inspection.getPartsStatus())) {
            return;
        }
        List<Fault> billable = inspection.getFaults().stream().filter(fault -> !fault.isRejected()).toList();
        BillingDocumentCommand command = command(inspection, billable, "Reserved");
        inspection.setEstimateSentAt(Instant.now());
        eventPublisher.publishEvent(new BillingDispatch(RabbitQueues.BILLING_ESTIMATE, command));
        if (inspection.getStatus() == InspectionStatus.COMPLETED) {
            eventPublisher.publishEvent(EstimateSentEvent.of(command.correlationId(), inspection.getVisitId(),
                    inspection.getId(), inspection.getTotalLaborHours(), command.parts().size()));
        }
        log.info("Estimate for visit {} sent to billing: {} work(s), {} part line(s)", inspection.getVisitId(),
                command.works().size(), command.parts().size());
    }

    public void sendInvoice(Inspection inspection) {
        BillingDocumentCommand command = command(inspection, inspection.getApprovedFaults(), "Used");
        eventPublisher.publishEvent(new BillingDispatch(RabbitQueues.BILLING_INVOICE, command));
        log.info("Final invoice for visit {} requested from billing: {} approved work(s), {} part line(s)",
                inspection.getVisitId(), inspection.getApprovedFaults().size(), command.parts().size());
    }

    private BillingDocumentCommand command(Inspection inspection, List<Fault> partsFrom, String reservedLabel) {
        Optional<ReceptionVisit> visit = receptionVisitRepository.findById(inspection.getVisitId());
        Map<String, VisitPart> prices = visitPartRepository.findByVisitIdOrderByPartNumberAsc(inspection.getVisitId())
                .stream()
                .collect(Collectors.toMap(VisitPart::getPartNumber, Function.identity()));

        List<BillingDocumentCommand.WorkItem> works = inspection.getFaultsByPriority().stream()
                .map(fault -> new BillingDocumentCommand.WorkItem(fault.getId(), fault.getTitle(),
                        fault.getCategory(), fault.getPriority(), fault.getMechanic().getFullName(),
                        fault.getLaborHours(), decision(fault.getApproval()), fault.getWarrantyVisitId(),
                        fault.isOrdered()))
                .toList();
        Map<String, String> names = partsFrom.stream()
                .flatMap(fault -> fault.getParts().stream())
                .collect(Collectors.toMap(part -> part.getPartNumber(), part -> part.getPartName(),
                        (first, second) -> first));
        List<BillingDocumentCommand.PartItem> parts = new ArrayList<>();
        partsStatusEvaluator.parts(partsFrom.stream().filter(fault -> fault.getWarrantyVisitId() == null).toList())
                .forEach(line -> parts.add(part(line, prices.get(line.partNumber()), names.get(line.partNumber()),
                        reservedLabel, null)));
        partsFrom.stream()
                .filter(fault -> fault.getWarrantyVisitId() != null)
                .forEach(fault -> partsStatusEvaluator.parts(List.of(fault)).forEach(line -> parts.add(
                        part(line, prices.get(line.partNumber()), names.get(line.partNumber()), reservedLabel,
                                fault.getWarrantyVisitId()))));

        return BillingDocumentCommand.of(
                MDC.get(MessageHeaders.MDC_CORRELATION_ID),
                inspection.getVisitId(),
                inspection.getId(),
                new BillingDocumentCommand.Customer(
                        visit.map(ReceptionVisit::getClientId).orElse(null),
                        visit.map(ReceptionVisit::getClientName).orElse(null),
                        visit.map(ReceptionVisit::getClientPhone).orElse(null),
                        visit.map(ReceptionVisit::getClientEmail).orElse(null),
                        visit.map(ReceptionVisit::getClientVisitCount).orElse(null)),
                new BillingDocumentCommand.Vehicle(
                        inspection.getPlateNumber(),
                        visit.map(ReceptionVisit::getVin).orElse(null),
                        visit.map(ReceptionVisit::getBrand).orElse(null),
                        visit.map(ReceptionVisit::getModel).orElse(null),
                        visit.map(ReceptionVisit::getManufactureYear).orElse(null),
                        visit.map(ReceptionVisit::getMileage).orElse(null),
                        visit.map(ReceptionVisit::getFuelType).orElse(null),
                        visit.map(ReceptionVisit::getEngineVolume).orElse(null),
                        visit.map(ReceptionVisit::getEnginePower).orElse(null)),
                new BillingDocumentCommand.VisitInfo(
                        visit.map(ReceptionVisit::getBayName).orElse(null),
                        visit.map(ReceptionVisit::getArrivedAt).orElse(inspection.getStartedAt()),
                        inspection.getInspector().getFullName(),
                        inspection.getEstimatedCompletionAt()),
                inspection.getComplaint(),
                works,
                parts);
    }

    private BillingDocumentCommand.PartItem part(PartLine line, VisitPart stock, String name, String reservedLabel,
                                                 Long warrantyVisitId) {
        if (stock == null) {
            return new BillingDocumentCommand.PartItem(line.partNumber(), name, line.quantity(), null,
                    "Awaiting reservation", warrantyVisitId);
        }
        String status = switch (stock.getStatus()) {
            case RESERVED -> reservedLabel;
            case MISSING -> "Ordered from supplier";
            case CONSUMED -> "Used";
        };
        return new BillingDocumentCommand.PartItem(line.partNumber(), stock.getPartName(), line.quantity(),
                stock.getUnitPrice(), status, warrantyVisitId);
    }

    private BillingDocumentCommand.Decision decision(ApprovalStatus approval) {
        return BillingDocumentCommand.Decision.valueOf(approval.name().toUpperCase(Locale.ROOT));
    }
}
