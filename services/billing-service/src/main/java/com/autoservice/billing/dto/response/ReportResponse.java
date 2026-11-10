package com.autoservice.billing.dto.response;

import com.autoservice.billing.model.PaymentMethod;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record ReportResponse(
        LocalDate from,
        LocalDate to,
        String currency,
        Summary summary,
        List<DailyRevenue> daily,
        List<MonthlyRevenue> monthly,
        List<MethodShare> paymentMethods,
        List<FaultCount> topFaults,
        List<PartUsage> topParts,
        RepairTime repairTime,
        List<BayUsage> bays
) {

    public record Summary(
            BigDecimal revenue,
            BigDecimal invoiced,
            long invoices,
            long paidInvoices,
            BigDecimal averageInvoice,
            BigDecimal discounts,
            BigDecimal warrantyCovered,
            BigDecimal outstanding
    ) {
    }

    public record DailyRevenue(LocalDate date, BigDecimal revenue, BigDecimal invoiced, long invoices) {
    }

    public record MonthlyRevenue(String month, BigDecimal revenue, BigDecimal invoiced, long invoices) {
    }

    public record MethodShare(PaymentMethod method, BigDecimal amount, long payments) {
    }

    public record FaultCount(String title, String category, long count, BigDecimal laborHours) {
    }

    public record PartUsage(String partNumber, String name, BigDecimal quantity, BigDecimal amount) {
    }

    public record RepairTime(long visits, BigDecimal averageHours, BigDecimal minHours, BigDecimal maxHours) {
    }

    public record BayUsage(String bay, long visits, BigDecimal hours, BigDecimal utilizationPercent) {
    }
}
