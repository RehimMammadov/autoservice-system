package com.autoservice.billing.dto.response;

import com.autoservice.billing.model.DocumentKind;
import com.autoservice.billing.model.DocumentStatus;
import com.autoservice.common.model.FuelType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record BillingDocumentResponse(
        Long id,
        DocumentKind kind,
        String number,
        Long visitId,
        Long inspectionId,
        DocumentStatus status,
        Client client,
        Car car,
        Visit visit,
        BigDecimal laborRate,
        BigDecimal laborHours,
        BigDecimal laborTotal,
        BigDecimal partsTotal,
        BigDecimal subtotal,
        BigDecimal discountPercent,
        BigDecimal discountAmount,
        int bonusPointsSpent,
        Integer bonusPointsEarned,
        BigDecimal warrantyAmount,
        BigDecimal total,
        BigDecimal prepaymentRequired,
        BigDecimal prepaidAmount,
        BigDecimal paidAmount,
        BigDecimal amountDue,
        BigDecimal refundDue,
        String currency,
        Instant issuedAt,
        Instant paidAt,
        List<BillingLineResponse> lines,
        List<PaymentResponse> payments
) {

    public record Client(Long id, String name, String phone, String email, Long visits) {
    }

    public record Car(String plateNumber, String vin, String model, Integer year, Integer mileage, FuelType fuelType,
                      BigDecimal engineVolume, Integer enginePower) {
    }

    public record Visit(String complaint, String bay, Instant arrivedAt, String inspector, Instant readyBy) {
    }
}
