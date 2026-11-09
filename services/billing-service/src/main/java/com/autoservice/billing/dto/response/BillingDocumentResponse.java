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
        String complaint,
        BigDecimal laborRate,
        BigDecimal laborHours,
        BigDecimal laborTotal,
        BigDecimal partsTotal,
        BigDecimal total,
        BigDecimal paidAmount,
        BigDecimal amountDue,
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
}
