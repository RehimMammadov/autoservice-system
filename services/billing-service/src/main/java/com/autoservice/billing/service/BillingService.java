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
import com.autoservice.common.event.billing.InvoiceStatusChangedEvent;
import com.autoservice.common.messaging.MessageHeaders;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.context.ApplicationEventPublisher;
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

    public static final String ORDERED_BY_CLIENT = "Ordered by client";

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final BillingDocumentRepository documentRepository;
    private final PaymentRepository paymentRepository;
    private final ProcessedCommandRepository processedCommandRepository;
    private final BillingProperties properties;
    private final BillingMapper billingMapper;
    private final BonusService bonusService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public void issue(DocumentKind kind, BillingDocumentCommand command) {
        if (processedCommandRepository.existsById(command.commandId())) {
            log.info("Duplicate {} command {} for visit {} skipped", kind, command.commandId(), command.visitId());
            return;
        }
        processedCommandRepository.save(new ProcessedCommand(command.commandId(), kind + "_COMMAND",
                command.visitId()));
        if (command.vehicle() == null || command.vehicle().plateNumber() == null) {
            throw new IllegalArgumentException("Billing command " + command.commandId() + " has no vehicle plate");
        }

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
        if (kind == DocumentKind.INVOICE) {
            applyPrepayment(document);
        }
        documentRepository.save(document);
        if (kind == DocumentKind.INVOICE) {
            settleBonuses(document);
            publishInvoiceStatus(document);
        }
        log.info("{} {} for visit {} ({}): subtotal {}, discount {}% = {}, warranty covers {}, total {} {}{}", kind,
                document.getNumber(), document.getVisitId(), document.getPlateNumber(), document.getSubtotal(),
                document.getDiscountPercent(), document.getDiscountAmount(), document.getWarrantyAmount(),
                document.getTotal(), document.getCurrency(),
                document.getPrepaymentRequired().signum() > 0
                        ? ", prepayment required " + document.getPrepaymentRequired() : "");
    }

    @Transactional
    public BillingDocumentResponse prepay(Long visitId, PaymentRequest request) {
        if (documentRepository.findByVisitIdAndKind(visitId, DocumentKind.INVOICE).isPresent()) {
            throw new ConflictException("Final invoice for visit " + visitId + " is already issued, pay the invoice");
        }
        BillingDocument estimate = documentRepository.findForUpdate(visitId, DocumentKind.ESTIMATE)
                .orElseThrow(() -> new NotFoundException("Estimate for visit " + visitId + " not found"));
        BigDecimal amount = register(estimate, request);
        estimate.setStatus(estimate.getPaidAmount().compareTo(estimate.getPrepaymentRequired()) >= 0
                ? DocumentStatus.PREPAID : DocumentStatus.ISSUED);
        log.info("Prepayment {} {} by {} for estimate {} (visit {}): prepaid {}, required {}, {}", amount,
                estimate.getCurrency(), request.method(), estimate.getNumber(), visitId, estimate.getPaidAmount(),
                estimate.getPrepaymentRequired(), estimate.getStatus());
        return response(estimate);
    }

    @Transactional
    public BillingDocumentResponse pay(Long invoiceId, PaymentRequest request) {
        BillingDocument invoice = documentRepository.findForUpdateById(invoiceId)
                .filter(document -> document.getKind() == DocumentKind.INVOICE)
                .orElseThrow(() -> new NotFoundException("Invoice " + invoiceId + " not found"));
        if (invoice.getStatus() == DocumentStatus.PAID) {
            throw new ConflictException("Invoice " + invoice.getNumber() + " is already paid");
        }
        BigDecimal amount = register(invoice, request);
        refreshInvoiceStatus(invoice);
        log.info("Payment {} {} by {} for invoice {} (visit {}): paid {}, due {}, {}", amount, invoice.getCurrency(),
                request.method(), invoice.getNumber(), invoice.getVisitId(), invoice.getPaidAmount(),
                invoice.getAmountDue(), invoice.getStatus());
        settleBonuses(invoice);
        publishInvoiceStatus(invoice);
        return response(invoice);
    }

    @Transactional
    public BillingDocumentResponse applyBonus(Long invoiceId, int points, String username) {
        BillingDocument invoice = invoiceForBonus(invoiceId);
        if (invoice.getBonusPointsSpent() > 0) {
            throw new ConflictException("Invoice " + invoice.getNumber() + " already has a bonus discount of "
                    + invoice.getBonusPointsSpent() + " bonuses, remove it first");
        }
        if (invoice.getSubtotal().signum() <= 0) {
            throw new BusinessRuleException("Invoice " + invoice.getNumber() + " has nothing to discount");
        }
        BillingProperties.Tier tier = bonusService.tier(points);
        int balance = bonusService.spend(invoice, tier.points(), username);
        invoice.setBonusPointsSpent(tier.points());
        invoice.setDiscountPercent(money(tier.percent()));
        reprice(invoice);
        log.info("Bonus discount {}% for {} bonuses applied to invoice {} by {}: total {}, due {}, balance {}",
                tier.percent(), tier.points(), invoice.getNumber(), username, invoice.getTotal(),
                invoice.getAmountDue(), balance);
        settleBonuses(invoice);
        publishInvoiceStatus(invoice, true);
        return response(invoice);
    }

    @Transactional
    public BillingDocumentResponse removeBonus(Long invoiceId, String username) {
        BillingDocument invoice = invoiceForBonus(invoiceId);
        int points = invoice.getBonusPointsSpent();
        if (points == 0) {
            throw new ConflictException("Invoice " + invoice.getNumber() + " has no bonus discount");
        }
        int balance = bonusService.giveBack(invoice, points, username);
        invoice.setBonusPointsSpent(0);
        invoice.setDiscountPercent(money(BigDecimal.ZERO));
        reprice(invoice);
        log.info("Bonus discount removed from invoice {} by {}: {} bonuses returned, total {}, balance {}",
                invoice.getNumber(), username, points, invoice.getTotal(), balance);
        publishInvoiceStatus(invoice, true);
        return response(invoice);
    }

    private BillingDocument invoiceForBonus(Long invoiceId) {
        BillingDocument invoice = documentRepository.findForUpdateById(invoiceId)
                .filter(document -> document.getKind() == DocumentKind.INVOICE)
                .orElseThrow(() -> new NotFoundException("Invoice " + invoiceId + " not found"));
        if (invoice.getStatus() == DocumentStatus.PAID) {
            throw new ConflictException("Invoice " + invoice.getNumber() + " is already paid");
        }
        if (invoice.getClientId() == null) {
            throw new BusinessRuleException("Invoice " + invoice.getNumber() + " has no client, bonuses cannot be used");
        }
        if (!payments(invoice).isEmpty()) {
            throw new ConflictException("Invoice " + invoice.getNumber()
                    + " already has payments, bonuses can be changed only before the first payment");
        }
        return invoice;
    }

    private void reprice(BillingDocument invoice) {
        BigDecimal subtotal = invoice.getSubtotal();
        BigDecimal discount = money(subtotal.multiply(invoice.getDiscountPercent())
                .divide(HUNDRED, 2, RoundingMode.HALF_UP));
        invoice.setDiscountAmount(discount);
        invoice.setTotal(subtotal.subtract(discount));
        BigDecimal prepaid = invoice.getPrepaidAmount();
        invoice.setPaidAmount(prepaid.min(invoice.getTotal()));
        invoice.setRefundDue(prepaid.subtract(invoice.getTotal()).max(BigDecimal.ZERO));
        refreshInvoiceStatus(invoice);
    }

    private void settleBonuses(BillingDocument invoice) {
        if (invoice.getStatus() == DocumentStatus.PAID && invoice.getBonusPointsEarned() == null) {
            invoice.setBonusPointsEarned(bonusService.earn(invoice));
        }
    }

    private void publishInvoiceStatus(BillingDocument invoice) {
        publishInvoiceStatus(invoice, false);
    }

    private void publishInvoiceStatus(BillingDocument invoice, boolean discountChanged) {
        eventPublisher.publishEvent(InvoiceStatusChangedEvent.of(MDC.get(MessageHeaders.MDC_CORRELATION_ID),
                invoice.getVisitId(), invoice.getNumber(), invoice.getStatus().name(), invoice.getTotal(),
                invoice.getAmountDue(), invoice.getCurrency(), invoice.getBonusPointsEarned(),
                bonusService.balance(invoice.getClientId()), discountChanged));
    }

    @Transactional(readOnly = true)
    public BillingDocumentResponse findByVisit(Long visitId, DocumentKind kind) {
        return response(getByVisit(visitId, kind));
    }

    @Transactional(readOnly = true)
    public BillingDocument getByVisit(Long visitId, DocumentKind kind) {
        BillingDocument document = documentRepository.findByVisitIdAndKind(visitId, kind)
                .orElseThrow(() -> new NotFoundException(label(kind) + " for visit " + visitId + " not found"));
        document.getLines().size();
        return document;
    }

    @Transactional(readOnly = true)
    public List<Payment> payments(BillingDocument document) {
        return paymentRepository.findByDocumentIdOrderByPaidAtAsc(document.getId());
    }

    @Transactional(readOnly = true)
    public List<BillingDocumentResponse> findAll(DocumentKind kind, DocumentStatus status, Long clientId) {
        List<BillingDocument> documents = clientId != null
                ? documentRepository.findByKindAndClientIdOrderByIssuedAtDesc(kind, clientId)
                : status == null
                ? documentRepository.findByKindOrderByIssuedAtDesc(kind)
                : documentRepository.findByKindAndStatusOrderByIssuedAtDesc(kind, status);
        return documents.stream()
                .filter(document -> status == null || document.getStatus() == status)
                .map(billingMapper::toSummary)
                .toList();
    }

    private BigDecimal register(BillingDocument document, PaymentRequest request) {
        BigDecimal amount = money(request.amount());
        if (amount.compareTo(document.getAmountDue()) > 0) {
            throw new BusinessRuleException("Payment " + amount + " exceeds the amount due " + document.getAmountDue()
                    + " " + document.getCurrency());
        }
        Payment payment = new Payment();
        payment.setDocument(document);
        payment.setAmount(amount);
        payment.setMethod(request.method());
        payment.setPaidAt(Instant.now());
        paymentRepository.save(payment);
        document.setPaidAmount(document.getPaidAmount().add(amount));
        return amount;
    }

    private void applyPrepayment(BillingDocument invoice) {
        BigDecimal prepaid = documentRepository.findByVisitIdAndKind(invoice.getVisitId(), DocumentKind.ESTIMATE)
                .map(BillingDocument::getPaidAmount)
                .orElse(BigDecimal.ZERO);
        invoice.setPrepaidAmount(prepaid);
        invoice.setPaidAmount(prepaid.min(invoice.getTotal()));
        invoice.setRefundDue(prepaid.subtract(invoice.getTotal()).max(BigDecimal.ZERO));
        refreshInvoiceStatus(invoice);
        if (invoice.getRefundDue().signum() > 0) {
            log.info("Prepayment {} exceeds invoice {} total {}: refund {} {} to the client", prepaid,
                    invoice.getNumber(), invoice.getTotal(), invoice.getRefundDue(), invoice.getCurrency());
        }
    }

    private void refreshInvoiceStatus(BillingDocument invoice) {
        if (invoice.getAmountDue().signum() <= 0) {
            invoice.setStatus(DocumentStatus.PAID);
            invoice.setPaidAt(Instant.now());
        } else {
            invoice.setStatus(invoice.getPaidAmount().signum() > 0
                    ? DocumentStatus.PARTIALLY_PAID : DocumentStatus.UNPAID);
            invoice.setPaidAt(null);
        }
    }

    private void fill(BillingDocument document, DocumentKind kind, BillingDocumentCommand command) {
        BillingDocumentCommand.Customer customer = command.customer();
        BillingDocumentCommand.Vehicle vehicle = command.vehicle();
        BillingDocumentCommand.VisitInfo visit = command.visit();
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
        if (visit != null) {
            document.setBayName(visit.bayName());
            document.setArrivedAt(visit.arrivedAt());
            document.setInspector(visit.inspector());
            document.setReadyBy(visit.readyBy());
        }
        document.setLaborRate(properties.laborRate());
        document.setCurrency(properties.currency());
        document.setIssuedAt(Instant.now());

        List<BillingLine> lines = new ArrayList<>();
        BigDecimal laborHours = BigDecimal.ZERO;
        BigDecimal laborTotal = BigDecimal.ZERO;
        BigDecimal warrantyTotal = BigDecimal.ZERO;
        for (BillingDocumentCommand.WorkItem work : command.works()) {
            boolean selected = kind == DocumentKind.ESTIMATE
                    ? work.decision() != Decision.REJECTED
                    : work.decision() == Decision.APPROVED;
            BigDecimal value = money(work.laborHours().multiply(properties.laborRate()));
            boolean charged = selected && !work.warranty();
            if (charged) {
                laborHours = laborHours.add(work.laborHours());
                laborTotal = laborTotal.add(value);
            }
            if (selected && work.warranty()) {
                warrantyTotal = warrantyTotal.add(value);
            }
            lines.add(new BillingLine(LineType.WORK, "FAULT-" + work.faultId(), work.title(),
                    (work.ordered() ? "SERVICE" : work.priority()) + " · " + work.category() + " · "
                            + work.mechanic(), work.laborHours(),
                    properties.laborRate(), charged ? value : money(BigDecimal.ZERO), charged,
                    selected && work.warranty(),
                    selected && work.warranty() ? "Warranty, visit #" + work.warrantyVisitId()
                            : work.ordered() ? ORDERED_BY_CLIENT : decisionNote(work.decision())));
        }
        BigDecimal partsTotal = BigDecimal.ZERO;
        for (BillingDocumentCommand.PartItem part : command.parts()) {
            boolean priced = part.unitPrice() != null;
            BigDecimal value = priced
                    ? money(part.unitPrice().multiply(BigDecimal.valueOf(part.quantity())))
                    : money(BigDecimal.ZERO);
            boolean charged = priced && !part.warranty();
            if (charged) {
                partsTotal = partsTotal.add(value);
            }
            if (part.warranty()) {
                warrantyTotal = warrantyTotal.add(value);
            }
            String note = part.warranty() ? "Warranty, visit #" + part.warrantyVisitId()
                    : priced ? part.stockStatus() : "Price unknown, not included";
            lines.add(new BillingLine(LineType.PART, part.partNumber(), part.partName(), null,
                    BigDecimal.valueOf(part.quantity()), part.unitPrice(), charged ? value : money(BigDecimal.ZERO),
                    charged, part.warranty(), note));
        }

        BigDecimal subtotal = money(laborTotal.add(partsTotal));
        BigDecimal discountPercent = kind == DocumentKind.INVOICE && document.getBonusPointsSpent() > 0
                ? document.getDiscountPercent() : money(BigDecimal.ZERO);
        BigDecimal discount = money(subtotal.multiply(discountPercent).divide(HUNDRED, 2, RoundingMode.HALF_UP));
        document.getLines().clear();
        document.getLines().addAll(lines);
        document.setLaborHours(laborHours);
        document.setLaborTotal(money(laborTotal));
        document.setPartsTotal(money(partsTotal));
        document.setSubtotal(subtotal);
        document.setDiscountPercent(discountPercent);
        document.setDiscountAmount(discount);
        document.setWarrantyAmount(money(warrantyTotal));
        document.setTotal(subtotal.subtract(discount));
        document.setPrepaymentRequired(kind == DocumentKind.ESTIMATE ? prepayment(partsTotal) : money(BigDecimal.ZERO));
        document.setPrepaidAmount(money(BigDecimal.ZERO));
        document.setRefundDue(money(BigDecimal.ZERO));
        document.setPaidAmount(money(BigDecimal.ZERO));
        document.setPaidAt(null);
    }

    private BigDecimal prepayment(BigDecimal partsTotal) {
        BillingProperties.Prepayment rule = properties.prepayment();
        if (partsTotal.compareTo(rule.partsThreshold()) < 0) {
            return money(BigDecimal.ZERO);
        }
        return money(partsTotal.multiply(rule.percent()).divide(HUNDRED, 2, RoundingMode.HALF_UP));
    }

    private BillingDocumentResponse response(BillingDocument document) {
        return billingMapper.toResponse(document, payments(document));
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
