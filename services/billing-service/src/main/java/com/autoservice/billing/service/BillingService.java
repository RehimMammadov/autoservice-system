package com.autoservice.billing.service;

import com.autoservice.billing.config.BillingProperties;
import com.autoservice.billing.dto.request.PaymentRequest;
import com.autoservice.billing.dto.response.BillingDocumentResponse;
import com.autoservice.billing.entity.BillingDocument;
import com.autoservice.billing.entity.BillingLine;
import com.autoservice.billing.entity.Payment;
import com.autoservice.billing.entity.ProcessedCommand;
import com.autoservice.billing.exception.BusinessRuleException;
import com.autoservice.billing.exception.ConflictException;
import com.autoservice.billing.exception.NotFoundException;
import com.autoservice.billing.mapper.BillingMapper;
import com.autoservice.billing.model.DocumentKind;
import com.autoservice.billing.model.DocumentStatus;
import com.autoservice.billing.model.LineType;
import com.autoservice.billing.repository.BillingDocumentRepository;
import com.autoservice.billing.repository.PaymentRepository;
import com.autoservice.billing.repository.ProcessedCommandRepository;
import com.autoservice.common.command.BillingDocumentCommand;
import com.autoservice.common.command.BillingDocumentCommand.Decision;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class BillingService {

    private final BillingDocumentRepository documentRepository;
    private final PaymentRepository paymentRepository;
    private final ProcessedCommandRepository processedCommandRepository;
    private final BillingProperties properties;
    private final BillingMapper billingMapper;

    @Transactional
    public void issue(DocumentKind kind, BillingDocumentCommand command) {
        if (processedCommandRepository.existsById(command.commandId())) {
            log.info("Duplicate {} command {} for visit {} skipped", kind, command.commandId(), command.visitId());
            return;
        }
        processedCommandRepository.save(new ProcessedCommand(command.commandId(), kind + "_COMMAND",
                command.visitId()));

        BillingDocument document = documentRepository.findForUpdate(command.visitId(), kind).orElse(null);
        if (document != null && document.hasPayments()) {
            log.warn("{} {} for visit {} already has payments, recalculation skipped", kind, document.getNumber(),
                    command.visitId());
            return;
        }
        if (document == null) {
            document = new BillingDocument();
            document.setKind(kind);
            document.setNumber(number(kind, command.visitId()));
            document.setVisitId(command.visitId());
        }
        fill(document, kind, command);
        documentRepository.save(document);
        log.info("{} {} for visit {} ({}): labor {} h = {}, parts {}, total {} {}", kind, document.getNumber(),
                document.getVisitId(), document.getPlateNumber(), document.getLaborHours(), document.getLaborTotal(),
                document.getPartsTotal(), document.getTotal(), document.getCurrency());
    }

    @Transactional
    public BillingDocumentResponse pay(Long invoiceId, PaymentRequest request) {
        BillingDocument invoice = documentRepository.findForUpdateById(invoiceId)
                .filter(document -> document.getKind() == DocumentKind.INVOICE)
                .orElseThrow(() -> new NotFoundException("Invoice " + invoiceId + " not found"));
        if (invoice.getStatus() == DocumentStatus.PAID) {
            throw new ConflictException("Invoice " + invoice.getNumber() + " is already paid");
        }
        BigDecimal amount = request.amount().setScale(2, RoundingMode.HALF_UP);
        if (amount.compareTo(invoice.getAmountDue()) > 0) {
            throw new BusinessRuleException("Payment " + amount + " exceeds the amount due " + invoice.getAmountDue()
                    + " " + invoice.getCurrency());
        }
        Instant now = Instant.now();
        Payment payment = new Payment();
        payment.setDocument(invoice);
        payment.setAmount(amount);
        payment.setMethod(request.method());
        payment.setPaidAt(now);
        paymentRepository.save(payment);

        invoice.setPaidAmount(invoice.getPaidAmount().add(amount));
        if (invoice.getAmountDue().signum() == 0) {
            invoice.setStatus(DocumentStatus.PAID);
            invoice.setPaidAt(now);
        } else {
            invoice.setStatus(DocumentStatus.PARTIALLY_PAID);
        }
        log.info("Payment {} {} by {} for invoice {} (visit {}): paid {}, due {}, {}", amount, invoice.getCurrency(),
                request.method(), invoice.getNumber(), invoice.getVisitId(), invoice.getPaidAmount(),
                invoice.getAmountDue(), invoice.getStatus());
        return response(invoice);
    }

    @Transactional(readOnly = true)
    public BillingDocumentResponse findByVisit(Long visitId, DocumentKind kind) {
        return documentRepository.findByVisitIdAndKind(visitId, kind)
                .map(this::response)
                .orElseThrow(() -> new NotFoundException(label(kind) + " for visit " + visitId + " not found"));
    }

    @Transactional(readOnly = true)
    public List<BillingDocumentResponse> findAll(DocumentKind kind, DocumentStatus status) {
        List<BillingDocument> documents = status == null
                ? documentRepository.findByKindOrderByIssuedAtDesc(kind)
                : documentRepository.findByKindAndStatusOrderByIssuedAtDesc(kind, status);
        return documents.stream().map(billingMapper::toSummary).toList();
    }

    private void fill(BillingDocument document, DocumentKind kind, BillingDocumentCommand command) {
        BillingDocumentCommand.Customer customer = command.customer();
        BillingDocumentCommand.Vehicle vehicle = command.vehicle();
        document.setInspectionId(command.inspectionId());
        document.setStatus(kind == DocumentKind.ESTIMATE ? DocumentStatus.ISSUED : DocumentStatus.UNPAID);
        document.setClientId(customer.clientId());
        document.setClientName(customer.name());
        document.setClientPhone(customer.phone());
        document.setClientEmail(customer.email());
        document.setClientVisits(customer.visitCount());
        document.setPlateNumber(vehicle.plateNumber());
        document.setVin(vehicle.vin());
        document.setCar(vehicle.brand() == null ? null : vehicle.brand() + " " + vehicle.model());
        document.setManufactureYear(vehicle.manufactureYear());
        document.setMileage(vehicle.mileage());
        document.setFuelType(vehicle.fuelType());
        document.setEngineVolume(vehicle.engineVolume());
        document.setEnginePower(vehicle.enginePower());
        document.setComplaint(command.complaint());
        document.setLaborRate(properties.laborRate());
        document.setCurrency(properties.currency());
        document.setIssuedAt(Instant.now());

        List<BillingLine> lines = new ArrayList<>();
        BigDecimal laborHours = BigDecimal.ZERO;
        BigDecimal laborTotal = BigDecimal.ZERO;
        for (BillingDocumentCommand.WorkItem work : command.works()) {
            boolean charged = kind == DocumentKind.ESTIMATE
                    ? work.decision() != Decision.REJECTED
                    : work.decision() == Decision.APPROVED;
            BigDecimal amount = charged ? money(work.laborHours().multiply(properties.laborRate())) : money(BigDecimal.ZERO);
            if (charged) {
                laborHours = laborHours.add(work.laborHours());
                laborTotal = laborTotal.add(amount);
            }
            lines.add(new BillingLine(LineType.WORK, "FAULT-" + work.faultId(), work.title(),
                    work.priority() + " · " + work.category() + " · " + work.mechanic(), work.laborHours(),
                    properties.laborRate(), amount, charged, decisionNote(work.decision())));
        }
        BigDecimal partsTotal = BigDecimal.ZERO;
        for (BillingDocumentCommand.PartItem part : command.parts()) {
            boolean priced = part.unitPrice() != null;
            BigDecimal amount = priced
                    ? money(part.unitPrice().multiply(BigDecimal.valueOf(part.quantity())))
                    : money(BigDecimal.ZERO);
            partsTotal = partsTotal.add(amount);
            lines.add(new BillingLine(LineType.PART, part.partNumber(), part.partName(), null,
                    BigDecimal.valueOf(part.quantity()), part.unitPrice(), amount, priced,
                    priced ? part.stockStatus() : "Price unknown, not included"));
        }
        document.getLines().clear();
        document.getLines().addAll(lines);
        document.setLaborHours(laborHours);
        document.setLaborTotal(money(laborTotal));
        document.setPartsTotal(money(partsTotal));
        document.setTotal(money(laborTotal.add(partsTotal)));
        document.setPaidAmount(BigDecimal.ZERO);
        document.setPaidAt(null);
    }

    private BillingDocumentResponse response(BillingDocument document) {
        return billingMapper.toResponse(document, paymentRepository.findByDocumentIdOrderByPaidAtAsc(document.getId()));
    }

    private String decisionNote(Decision decision) {
        return switch (decision) {
            case APPROVED -> "Approved";
            case REJECTED -> "Rejected by client";
            case PENDING -> "Awaiting approval";
        };
    }

    private String number(DocumentKind kind, Long visitId) {
        return (kind == DocumentKind.ESTIMATE ? "EST-" : "INV-") + String.format(Locale.ROOT, "%06d", visitId);
    }

    private String label(DocumentKind kind) {
        return kind == DocumentKind.ESTIMATE ? "Estimate" : "Invoice";
    }

    private BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
