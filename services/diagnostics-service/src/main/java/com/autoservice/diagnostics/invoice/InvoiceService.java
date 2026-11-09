package com.autoservice.diagnostics.invoice;

import com.autoservice.diagnostics.config.InvoiceProperties;
import com.autoservice.diagnostics.entity.Fault;
import com.autoservice.diagnostics.entity.FaultPart;
import com.autoservice.diagnostics.entity.Inspection;
import com.autoservice.diagnostics.entity.ReceptionVisit;
import com.autoservice.diagnostics.entity.VisitPart;
import com.autoservice.diagnostics.exception.ConflictException;
import com.autoservice.diagnostics.exception.NotFoundException;
import com.autoservice.diagnostics.model.ApprovalStatus;
import com.autoservice.diagnostics.model.InspectionStatus;
import com.autoservice.diagnostics.repository.InspectionRepository;
import com.autoservice.diagnostics.repository.ReceptionVisitRepository;
import com.autoservice.diagnostics.repository.VisitPartRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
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
public class InvoiceService {

    private static final Set<InspectionStatus> NOT_INVOICEABLE =
            EnumSet.of(InspectionStatus.IN_PROGRESS, InspectionStatus.CANCELLED);
    private static final String EMPTY = "—";

    private final InspectionRepository inspectionRepository;
    private final ReceptionVisitRepository receptionVisitRepository;
    private final VisitPartRepository visitPartRepository;
    private final InvoiceProperties properties;
    private final PdfRenderer pdfRenderer;

    @Transactional(readOnly = true)
    public byte[] renderPdf(Long visitId) {
        InvoiceDocument document = build(visitId);
        byte[] pdf = pdfRenderer.render("invoice", Map.of("doc", document));
        log.info("{} {} generated for visit {}: total {} {}, {} bytes", document.title(), document.number(),
                visitId, document.totals().total(), document.totals().currency(), pdf.length);
        return pdf;
    }

    @Transactional(readOnly = true)
    public InvoiceDocument build(Long visitId) {
        Inspection inspection = inspectionRepository.findByVisitId(visitId)
                .orElseThrow(() -> new NotFoundException("Inspection for visit " + visitId + " not found"));
        if (NOT_INVOICEABLE.contains(inspection.getStatus())) {
            throw new ConflictException("Invoice for visit " + visitId + " is not available: inspection is "
                    + inspection.getStatus());
        }
        Optional<ReceptionVisit> reception = receptionVisitRepository.findById(visitId);
        Map<String, VisitPart> visitParts = visitPartRepository.findByVisitIdOrderByPartNumberAsc(visitId).stream()
                .collect(Collectors.toMap(VisitPart::getPartNumber, Function.identity()));

        List<InvoiceDocument.WorkLine> works = new ArrayList<>();
        BigDecimal laborHours = BigDecimal.ZERO;
        BigDecimal laborTotal = BigDecimal.ZERO;
        int index = 1;
        for (Fault fault : inspection.getFaultsByPriority()) {
            boolean charged = fault.getApproval() != ApprovalStatus.REJECTED;
            BigDecimal amount = fault.getLaborHours().multiply(properties.laborRate());
            if (charged) {
                laborHours = laborHours.add(fault.getLaborHours());
                laborTotal = laborTotal.add(amount);
            }
            works.add(new InvoiceDocument.WorkLine(index++, fault.getTitle(), label(fault.getCategory().name()),
                    label(fault.getPriority().name()), fault.getMechanic().getFullName(),
                    hours(fault.getLaborHours()), money(properties.laborRate()),
                    charged ? money(amount) : money(BigDecimal.ZERO), decision(fault.getApproval()), charged));
        }

        List<InvoiceDocument.PartRow> parts = new ArrayList<>();
        BigDecimal partsTotal = BigDecimal.ZERO;
        index = 1;
        for (Map.Entry<String, PartTotal> entry : chargedParts(inspection).entrySet()) {
            VisitPart stock = visitParts.get(entry.getKey());
            BigDecimal unitPrice = stock != null ? stock.getUnitPrice() : null;
            BigDecimal amount = unitPrice != null ? unitPrice.multiply(BigDecimal.valueOf(entry.getValue().quantity)) : null;
            if (amount != null) {
                partsTotal = partsTotal.add(amount);
            }
            parts.add(new InvoiceDocument.PartRow(index++, entry.getKey(),
                    stock != null ? stock.getPartName() : entry.getValue().name, entry.getValue().quantity,
                    unitPrice != null ? money(unitPrice) : EMPTY, amount != null ? money(amount) : EMPTY,
                    stock != null ? label(stock.getStatus().name()) : "Awaiting reservation"));
        }

        boolean finalInvoice = inspection.getRepairCompletedAt() != null;
        return new InvoiceDocument(
                finalInvoice ? "INVOICE" : "ESTIMATE",
                "INV-" + String.format("%06d", visitId),
                date(Instant.now()),
                new InvoiceDocument.Company(properties.companyName(), properties.companyAddress(),
                        properties.companyPhone()),
                visit(inspection, reception),
                client(reception),
                car(inspection, reception),
                works,
                parts,
                new InvoiceDocument.Totals(hours(laborHours), money(laborTotal), money(partsTotal),
                        money(laborTotal.add(partsTotal)), properties.currency()),
                notes(inspection, parts));
    }

    private InvoiceDocument.Visit visit(Inspection inspection, Optional<ReceptionVisit> reception) {
        return new InvoiceDocument.Visit(
                inspection.getVisitId(),
                label(inspection.getStatus().name()),
                reception.map(ReceptionVisit::getBayName).orElse(EMPTY),
                reception.map(ReceptionVisit::getArrivedAt).map(this::date).orElse(date(inspection.getStartedAt())),
                reception.map(ReceptionVisit::getReleasedAt).map(this::date).orElse(EMPTY),
                inspection.getComplaint(),
                inspection.getInspector().getFullName(),
                inspection.getEstimatedCompletionAt() != null ? date(inspection.getEstimatedCompletionAt()) : EMPTY);
    }

    private InvoiceDocument.Client client(Optional<ReceptionVisit> reception) {
        return new InvoiceDocument.Client(
                reception.map(ReceptionVisit::getClientName).orElse(EMPTY),
                reception.map(ReceptionVisit::getClientPhone).orElse(EMPTY),
                reception.map(ReceptionVisit::getClientEmail).orElse(EMPTY),
                reception.map(ReceptionVisit::getClientVisitCount).map(String::valueOf).orElse(EMPTY));
    }

    private InvoiceDocument.Car car(Inspection inspection, Optional<ReceptionVisit> reception) {
        String brandModel = reception.filter(visit -> visit.getBrand() != null)
                .map(visit -> visit.getBrand() + " " + visit.getModel())
                .orElse(EMPTY);
        return new InvoiceDocument.Car(
                inspection.getPlateNumber(),
                reception.map(ReceptionVisit::getVin).orElse(EMPTY),
                brandModel,
                reception.map(ReceptionVisit::getManufactureYear).map(String::valueOf).orElse(EMPTY),
                reception.map(ReceptionVisit::getMileage).map(mileage -> String.format(Locale.ROOT, "%,d km", mileage))
                        .orElse(EMPTY),
                reception.map(ReceptionVisit::getFuelType).map(fuel -> label(fuel.name())).orElse(EMPTY),
                reception.map(ReceptionVisit::getEngineVolume).map(volume -> volume.toPlainString() + " L")
                        .orElse(EMPTY),
                reception.map(ReceptionVisit::getEnginePower).map(power -> power + " hp").orElse(EMPTY));
    }

    private List<String> notes(Inspection inspection, List<InvoiceDocument.PartRow> parts) {
        List<String> notes = new ArrayList<>();
        if (inspection.getRepairCompletedAt() == null) {
            notes.add("Preliminary estimate. The final invoice is issued after the repair is completed.");
        }
        if (inspection.getFaults().stream().anyMatch(fault -> fault.getApproval() == ApprovalStatus.PENDING)) {
            notes.add("Some works are awaiting client approval and are included in the estimate.");
        }
        if (parts.stream().anyMatch(part -> EMPTY.equals(part.unitPrice()))) {
            notes.add("Parts without a price are not reserved yet and are not included in the total.");
        }
        if (inspection.getFaults().stream().anyMatch(fault -> fault.getApproval() == ApprovalStatus.REJECTED)) {
            notes.add("Works rejected by the client are listed for reference and are not charged.");
        }
        return notes;
    }

    private Map<String, PartTotal> chargedParts(Inspection inspection) {
        Map<String, PartTotal> totals = new LinkedHashMap<>();
        inspection.getFaultsByPriority().stream()
                .filter(fault -> fault.getApproval() != ApprovalStatus.REJECTED)
                .flatMap(fault -> fault.getParts().stream())
                .forEach(part -> totals.merge(part.getPartNumber(), new PartTotal(part), PartTotal::plus));
        return totals;
    }

    private String decision(ApprovalStatus approval) {
        return switch (approval) {
            case APPROVED -> "Approved";
            case REJECTED -> "Rejected by client";
            case PENDING -> "Awaiting approval";
        };
    }

    private String label(String value) {
        String lower = value.replace('_', ' ').toLowerCase(Locale.ROOT);
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    private String date(Instant instant) {
        return DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
                .withZone(ZoneId.of(properties.zone()))
                .format(instant);
    }

    private String money(BigDecimal value) {
        DecimalFormat format = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.ROOT));
        return format.format(value.setScale(2, RoundingMode.HALF_UP));
    }

    private String hours(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private record PartTotal(String name, int quantity) {

        PartTotal(FaultPart part) {
            this(part.getPartName(), part.getQuantity());
        }

        PartTotal plus(PartTotal other) {
            return new PartTotal(name, quantity + other.quantity);
        }
    }
}
