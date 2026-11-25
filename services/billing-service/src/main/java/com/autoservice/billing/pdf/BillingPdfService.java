package com.autoservice.billing.pdf;

import com.autoservice.billing.config.BillingProperties;
import com.autoservice.billing.entity.BillingDocument;
import com.autoservice.billing.entity.BillingLine;
import com.autoservice.billing.entity.Payment;
import com.autoservice.billing.model.DocumentKind;
import com.autoservice.billing.model.DocumentStatus;
import com.autoservice.billing.model.LineType;
import com.autoservice.billing.service.BillingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class BillingPdfService {

    private static final String EMPTY = "—";

    private final BillingService billingService;
    private final PdfRenderer pdfRenderer;
    private final BillingProperties properties;

    public byte[] render(Long visitId, DocumentKind kind) {
        BillingDocument document = billingService.getByVisit(visitId, kind);
        PdfView view = view(document, billingService.payments(document));
        byte[] pdf = pdfRenderer.render("billing-document", Map.of("doc", view));
        log.info("{} {} rendered as PDF for visit {}: total {} {}, {} bytes", view.title(), view.number(), visitId,
                document.getTotal(), document.getCurrency(), pdf.length);
        return pdf;
    }

    private PdfView view(BillingDocument document, List<Payment> payments) {
        boolean invoice = document.getKind() == DocumentKind.INVOICE;
        String currency = document.getCurrency();
        return new PdfView(
                invoice ? "INVOICE" : "ESTIMATE",
                document.getNumber(),
                date(document.getIssuedAt()),
                label(document.getStatus().name()),
                document.getStatus() == DocumentStatus.PAID || document.getStatus() == DocumentStatus.PREPAID,
                new PdfView.Company(properties.company().name(), properties.company().address(),
                        properties.company().phone()),
                new PdfView.Client(text(document.getClientName()), text(document.getClientPhone()),
                        text(document.getClientEmail()), text(document.getClientVisits())),
                new PdfView.Car(document.getPlateNumber(), text(document.getVin()), text(document.getCar()),
                        text(document.getManufactureYear()),
                        Optional.ofNullable(document.getMileage())
                                .map(mileage -> String.format(Locale.ROOT, "%,d km", mileage)).orElse(EMPTY),
                        Optional.ofNullable(document.getFuelType()).map(fuel -> label(fuel.name())).orElse(EMPTY),
                        Optional.ofNullable(document.getEngineVolume())
                                .map(volume -> volume.toPlainString() + " L").orElse(EMPTY),
                        Optional.ofNullable(document.getEnginePower()).map(power -> power + " hp").orElse(EMPTY)),
                new PdfView.Visit(document.getVisitId(), text(document.getBayName()), date(document.getArrivedAt()),
                        text(document.getInspector()), date(document.getReadyBy()), text(document.getComplaint())),
                lines(document, LineType.WORK, line -> line.getQuantity().setScale(2, RoundingMode.HALF_UP).toPlainString()),
                lines(document, LineType.PART, line -> line.getQuantity().stripTrailingZeros().toPlainString()),
                totals(document),
                new PdfView.Total(invoice ? "Total" : "Estimated total", money(document.getTotal()) + " " + currency,
                        true),
                payment(document, payments, invoice),
                notes(document, invoice));
    }

    private List<PdfView.Line> lines(BillingDocument document, LineType type, Function<BillingLine, String> quantity) {
        List<PdfView.Line> lines = new ArrayList<>();
        for (BillingLine line : document.getLines()) {
            if (line.getType() != type) {
                continue;
            }
            lines.add(new PdfView.Line(lines.size() + 1, line.getReference(), line.getDescription(),
                    details(line.getDetails()), quantity.apply(line),
                    line.getUnitPrice() == null ? EMPTY : money(line.getUnitPrice()), money(line.getAmount()),
                    text(line.getNote()), line.isCharged(), line.isWarranty()));
        }
        return lines;
    }

    private List<PdfView.Total> totals(BillingDocument document) {
        String currency = document.getCurrency();
        List<PdfView.Total> totals = new ArrayList<>();
        totals.add(new PdfView.Total("Labor (" + document.getLaborHours().setScale(2, RoundingMode.HALF_UP) + " h × "
                + money(document.getLaborRate()) + ")", money(document.getLaborTotal()) + " " + currency, false));
        totals.add(new PdfView.Total("Parts", money(document.getPartsTotal()) + " " + currency, false));
        totals.add(new PdfView.Total("Subtotal", money(document.getSubtotal()) + " " + currency, false));
        if (document.getDiscountAmount().signum() > 0) {
            String percent = document.getDiscountPercent().stripTrailingZeros().toPlainString() + "%";
            String label = document.getBonusPointsSpent() > 0
                    ? "Bonus discount " + percent + " (" + document.getBonusPointsSpent() + " bonuses)"
                    : "Discount " + percent;
            totals.add(new PdfView.Total(label, "-" + money(document.getDiscountAmount()) + " " + currency, false));
        }
        if (document.getWarrantyAmount().signum() > 0) {
            totals.add(new PdfView.Total("Covered by warranty", money(document.getWarrantyAmount()) + " " + currency,
                    false));
        }
        return totals;
    }

    private List<PdfView.Total> payment(BillingDocument document, List<Payment> payments, boolean invoice) {
        String currency = document.getCurrency();
        List<PdfView.Total> rows = new ArrayList<>();
        if (!invoice) {
            if (document.getPrepaymentRequired().signum() > 0) {
                rows.add(new PdfView.Total("Prepayment required for parts",
                        money(document.getPrepaymentRequired()) + " " + currency, true));
            }
            if (document.getPaidAmount().signum() > 0) {
                rows.add(new PdfView.Total("Prepaid", money(document.getPaidAmount()) + " " + currency, false));
            }
            return rows;
        }
        if (document.getPrepaidAmount().signum() > 0) {
            rows.add(new PdfView.Total("Prepayment from estimate", money(document.getPrepaidAmount()) + " " + currency,
                    false));
        }
        for (Payment payment : payments) {
            rows.add(new PdfView.Total("Paid " + label(payment.getMethod().name()) + ", " + date(payment.getPaidAt()),
                    money(payment.getAmount()) + " " + currency, false));
        }
        rows.add(new PdfView.Total("Amount due", money(document.getAmountDue().max(BigDecimal.ZERO)) + " " + currency,
                true));
        if (document.getRefundDue().signum() > 0) {
            rows.add(new PdfView.Total("Refund to client", money(document.getRefundDue()) + " " + currency, true));
        }
        return rows;
    }

    private List<String> notes(BillingDocument document, boolean invoice) {
        List<String> notes = new ArrayList<>();
        if (!invoice) {
            notes.add("Preliminary estimate. The final invoice is issued after the repair is completed.");
        }
        if (invoice) {
            notes.add("Bonus program: 1 " + document.getCurrency() + " paid = 1 bonus. " + properties.bonus().tiers()
                    .stream()
                    .map(tier -> tier.points() + " bonuses = " + tier.percent().stripTrailingZeros().toPlainString()
                            + "%")
                    .collect(Collectors.joining(", ")) + " discount on the next visit.");
        }
        if (invoice && document.getBonusPointsEarned() != null && document.getBonusPointsEarned() > 0) {
            notes.add(document.getBonusPointsEarned() + " bonuses earned with this invoice.");
        }
        if (document.getLines().stream().anyMatch(line -> BillingService.ORDERED_BY_CLIENT.equals(line.getNote()))) {
            notes.add("Service works ordered by the client at reception are approved in advance.");
        }
        if (document.getWarrantyAmount().signum() > 0) {
            notes.add("Faults that returned within 30 days after the previous repair are fixed free of charge.");
        }
        if (!invoice && document.getPrepaymentRequired().signum() > 0) {
            notes.add("Parts above " + money(properties.prepayment().partsThreshold()) + " " + document.getCurrency()
                    + " are ordered after a " + properties.prepayment().percent().stripTrailingZeros().toPlainString()
                    + "% prepayment.");
        }
        if (document.getLines().stream().anyMatch(line -> !line.isCharged() && !line.isWarranty())) {
            notes.add("Rejected works and parts without a price are listed for reference and are not charged.");
        }
        return notes;
    }

    private String details(String details) {
        if (details == null) {
            return EMPTY;
        }
        String[] parts = details.split(" · ");
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < parts.length; i++) {
            labels.add(i < 2 ? label(parts[i]) : parts[i]);
        }
        return String.join(" · ", labels);
    }

    private String label(String value) {
        String lower = value.replace('_', ' ').toLowerCase(Locale.ROOT);
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    private String text(Object value) {
        return value == null ? EMPTY : value.toString();
    }

    private String date(Instant instant) {
        if (instant == null) {
            return EMPTY;
        }
        return DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
                .withZone(ZoneId.of(properties.timeZone()))
                .format(instant);
    }

    private String money(BigDecimal value) {
        DecimalFormat format = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.ROOT));
        return format.format(value.setScale(2, RoundingMode.HALF_UP));
    }
}
