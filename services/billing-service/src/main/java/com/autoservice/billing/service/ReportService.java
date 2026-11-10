package com.autoservice.billing.service;

import com.autoservice.billing.config.BillingProperties;
import com.autoservice.billing.dto.response.ReportResponse;
import com.autoservice.billing.dto.response.ReportResponse.BayUsage;
import com.autoservice.billing.dto.response.ReportResponse.DailyRevenue;
import com.autoservice.billing.dto.response.ReportResponse.FaultCount;
import com.autoservice.billing.dto.response.ReportResponse.MethodShare;
import com.autoservice.billing.dto.response.ReportResponse.MonthlyRevenue;
import com.autoservice.billing.dto.response.ReportResponse.PartUsage;
import com.autoservice.billing.dto.response.ReportResponse.RepairTime;
import com.autoservice.billing.dto.response.ReportResponse.Summary;
import com.autoservice.billing.entity.BillingDocument;
import com.autoservice.billing.entity.BillingLine;
import com.autoservice.billing.entity.Payment;
import com.autoservice.billing.exception.BusinessRuleException;
import com.autoservice.billing.model.DocumentKind;
import com.autoservice.billing.model.DocumentStatus;
import com.autoservice.billing.model.LineType;
import com.autoservice.billing.model.PaymentMethod;
import com.autoservice.billing.repository.BillingDocumentRepository;
import com.autoservice.billing.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class ReportService {

    static final int MAX_DAYS = 366;
    static final int DEFAULT_DAYS = 30;
    static final int TOP_SIZE = 5;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal SECONDS_PER_HOUR = BigDecimal.valueOf(3600);
    private static final String DETAILS_SEPARATOR = " · ";

    private final BillingDocumentRepository documentRepository;
    private final PaymentRepository paymentRepository;
    private final BillingProperties properties;

    @Transactional(readOnly = true)
    public ReportResponse report(LocalDate requestedFrom, LocalDate requestedTo) {
        ZoneId zone = ZoneId.of(properties.timeZone());
        LocalDate to = requestedTo != null ? requestedTo : LocalDate.now(zone);
        LocalDate from = requestedFrom != null ? requestedFrom : to.minusDays(DEFAULT_DAYS - 1L);
        if (from.isAfter(to)) {
            throw new BusinessRuleException("'from' must not be after 'to'");
        }
        long days = ChronoUnit.DAYS.between(from, to) + 1;
        if (days > MAX_DAYS) {
            throw new BusinessRuleException("Report period cannot be longer than " + MAX_DAYS + " days");
        }

        Instant start = from.atStartOfDay(zone).toInstant();
        Instant end = to.plusDays(1).atStartOfDay(zone).toInstant();
        List<BillingDocument> invoices = documentRepository
                .findByKindAndIssuedAtGreaterThanEqualAndIssuedAtLessThan(DocumentKind.INVOICE, start, end);
        List<Payment> payments = paymentRepository.findByPaidAtGreaterThanEqualAndPaidAtLessThan(start, end);

        return new ReportResponse(
                from,
                to,
                properties.currency(),
                summary(invoices, payments),
                daily(from, to, zone, invoices, payments),
                monthly(from, to, zone, invoices, payments),
                paymentMethods(payments),
                topFaults(invoices),
                topParts(invoices),
                repairTime(invoices),
                bays(invoices, days));
    }

    private Summary summary(List<BillingDocument> invoices, List<Payment> payments) {
        BigDecimal invoiced = sum(invoices.stream().map(BillingDocument::getTotal));
        long paid = invoices.stream().filter(invoice -> invoice.getStatus() == DocumentStatus.PAID).count();
        BigDecimal average = invoices.isEmpty()
                ? BigDecimal.ZERO
                : invoiced.divide(BigDecimal.valueOf(invoices.size()), 2, RoundingMode.HALF_UP);
        BigDecimal outstanding = sum(documentRepository
                .findByKindAndStatusIn(DocumentKind.INVOICE, EnumSet.of(DocumentStatus.UNPAID, DocumentStatus.PARTIALLY_PAID))
                .stream()
                .map(BillingDocument::getAmountDue));
        return new Summary(
                sum(payments.stream().map(Payment::getAmount)),
                invoiced,
                invoices.size(),
                paid,
                average,
                sum(invoices.stream().map(BillingDocument::getDiscountAmount)),
                sum(invoices.stream().map(BillingDocument::getWarrantyAmount)),
                outstanding);
    }

    private List<DailyRevenue> daily(LocalDate from, LocalDate to, ZoneId zone, List<BillingDocument> invoices,
                                     List<Payment> payments) {
        Map<LocalDate, BigDecimal> revenue = payments.stream().collect(Collectors.groupingBy(
                payment -> LocalDate.ofInstant(payment.getPaidAt(), zone),
                Collectors.reducing(BigDecimal.ZERO, Payment::getAmount, BigDecimal::add)));
        Map<LocalDate, List<BillingDocument>> issued = invoices.stream().collect(Collectors.groupingBy(
                invoice -> LocalDate.ofInstant(invoice.getIssuedAt(), zone)));
        return from.datesUntil(to.plusDays(1))
                .map(date -> {
                    List<BillingDocument> ofDay = issued.getOrDefault(date, List.of());
                    return new DailyRevenue(date, revenue.getOrDefault(date, BigDecimal.ZERO),
                            sum(ofDay.stream().map(BillingDocument::getTotal)), ofDay.size());
                })
                .toList();
    }

    private List<MonthlyRevenue> monthly(LocalDate from, LocalDate to, ZoneId zone, List<BillingDocument> invoices,
                                         List<Payment> payments) {
        Map<YearMonth, BigDecimal> revenue = payments.stream().collect(Collectors.groupingBy(
                payment -> YearMonth.from(LocalDate.ofInstant(payment.getPaidAt(), zone)),
                Collectors.reducing(BigDecimal.ZERO, Payment::getAmount, BigDecimal::add)));
        Map<YearMonth, List<BillingDocument>> issued = invoices.stream().collect(Collectors.groupingBy(
                invoice -> YearMonth.from(LocalDate.ofInstant(invoice.getIssuedAt(), zone))));
        return Stream.iterate(YearMonth.from(from), month -> !month.isAfter(YearMonth.from(to)), month -> month.plusMonths(1))
                .map(month -> {
                    List<BillingDocument> ofMonth = issued.getOrDefault(month, List.of());
                    return new MonthlyRevenue(month.toString(), revenue.getOrDefault(month, BigDecimal.ZERO),
                            sum(ofMonth.stream().map(BillingDocument::getTotal)), ofMonth.size());
                })
                .toList();
    }

    private List<MethodShare> paymentMethods(List<Payment> payments) {
        Map<PaymentMethod, List<Payment>> byMethod = payments.stream()
                .collect(Collectors.groupingBy(Payment::getMethod));
        return Arrays.stream(PaymentMethod.values())
                .map(method -> {
                    List<Payment> ofMethod = byMethod.getOrDefault(method, List.of());
                    return new MethodShare(method, sum(ofMethod.stream().map(Payment::getAmount)), ofMethod.size());
                })
                .toList();
    }

    private List<FaultCount> topFaults(List<BillingDocument> invoices) {
        Map<String, List<BillingLine>> byTitle = performed(invoices, LineType.WORK)
                .collect(Collectors.groupingBy(line -> line.getDescription().trim(), LinkedHashMap::new, Collectors.toList()));
        return byTitle.entrySet().stream()
                .map(entry -> new FaultCount(
                        entry.getKey(),
                        category(entry.getValue().getFirst().getDetails()),
                        entry.getValue().size(),
                        sum(entry.getValue().stream().map(BillingLine::getQuantity))))
                .sorted(Comparator.comparingLong(FaultCount::count).reversed()
                        .thenComparing(FaultCount::laborHours, Comparator.reverseOrder()))
                .limit(TOP_SIZE)
                .toList();
    }

    private List<PartUsage> topParts(List<BillingDocument> invoices) {
        Map<String, List<BillingLine>> byPart = performed(invoices, LineType.PART)
                .collect(Collectors.groupingBy(BillingLine::getReference, LinkedHashMap::new, Collectors.toList()));
        return byPart.entrySet().stream()
                .map(entry -> new PartUsage(
                        entry.getKey(),
                        entry.getValue().getFirst().getDescription(),
                        sum(entry.getValue().stream().map(BillingLine::getQuantity)),
                        sum(entry.getValue().stream().map(line -> line.getUnitPrice() == null
                                ? BigDecimal.ZERO
                                : line.getUnitPrice().multiply(line.getQuantity())))))
                .sorted(Comparator.comparing(PartUsage::quantity).reversed()
                        .thenComparing(PartUsage::amount, Comparator.reverseOrder()))
                .limit(TOP_SIZE)
                .toList();
    }

    private RepairTime repairTime(List<BillingDocument> invoices) {
        List<BigDecimal> hours = invoices.stream()
                .filter(invoice -> invoice.getArrivedAt() != null)
                .map(invoice -> hoursBetween(invoice.getArrivedAt(), invoice.getIssuedAt()))
                .toList();
        if (hours.isEmpty()) {
            return new RepairTime(0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }
        return new RepairTime(
                hours.size(),
                sum(hours.stream()).divide(BigDecimal.valueOf(hours.size()), 1, RoundingMode.HALF_UP),
                hours.stream().min(Comparator.naturalOrder()).orElseThrow(),
                hours.stream().max(Comparator.naturalOrder()).orElseThrow());
    }

    private List<BayUsage> bays(List<BillingDocument> invoices, long days) {
        BigDecimal periodHours = BigDecimal.valueOf(days * 24);
        Map<String, List<BillingDocument>> byBay = invoices.stream()
                .filter(invoice -> invoice.getBayName() != null && invoice.getArrivedAt() != null)
                .collect(Collectors.groupingBy(BillingDocument::getBayName));
        return byBay.entrySet().stream()
                .map(entry -> {
                    BigDecimal hours = sum(entry.getValue().stream()
                            .map(invoice -> hoursBetween(invoice.getArrivedAt(), invoice.getIssuedAt())));
                    BigDecimal percent = hours.multiply(HUNDRED).divide(periodHours, 1, RoundingMode.HALF_UP);
                    return new BayUsage(entry.getKey(), entry.getValue().size(), hours, percent.min(HUNDRED));
                })
                .sorted(Comparator.comparing(BayUsage::bay, Comparator.comparing(ReportService::bayOrder)))
                .toList();
    }

    private Stream<BillingLine> performed(List<BillingDocument> invoices, LineType type) {
        return invoices.stream()
                .flatMap(invoice -> invoice.getLines().stream())
                .filter(line -> line.getType() == type)
                .filter(line -> line.isCharged() || line.isWarranty());
    }

    private static String category(String details) {
        if (details == null) {
            return null;
        }
        String[] parts = details.split(DETAILS_SEPARATOR);
        return parts.length > 1 ? parts[1].trim() : null;
    }

    private static BigDecimal hoursBetween(Instant start, Instant end) {
        long seconds = Math.max(0, Duration.between(start, end).toSeconds());
        return BigDecimal.valueOf(seconds).divide(SECONDS_PER_HOUR, 1, RoundingMode.HALF_UP);
    }

    private static String bayOrder(String bay) {
        String digits = bay.replaceAll("\\D", "");
        return digits.isEmpty() ? bay : String.format("%05d", Integer.parseInt(digits));
    }

    private static BigDecimal sum(Stream<BigDecimal> values) {
        return values.filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
