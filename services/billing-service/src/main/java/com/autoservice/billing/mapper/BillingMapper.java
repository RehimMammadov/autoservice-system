package com.autoservice.billing.mapper;

import com.autoservice.billing.dto.response.BillingDocumentResponse;
import com.autoservice.billing.dto.response.BillingLineResponse;
import com.autoservice.billing.dto.response.PaymentResponse;
import com.autoservice.billing.entity.BillingDocument;
import com.autoservice.billing.entity.BillingLine;
import com.autoservice.billing.entity.Payment;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Component
public class BillingMapper {

    public BillingDocumentResponse toResponse(BillingDocument document, List<Payment> payments) {
        List<BillingLineResponse> lines = new ArrayList<>();
        for (int i = 0; i < document.getLines().size(); i++) {
            lines.add(toLine(i + 1, document.getLines().get(i)));
        }
        return new BillingDocumentResponse(
                document.getId(),
                document.getKind(),
                document.getNumber(),
                document.getVisitId(),
                document.getInspectionId(),
                document.getStatus(),
                new BillingDocumentResponse.Client(document.getClientId(), document.getClientName(),
                        document.getClientPhone(), document.getClientEmail(), document.getClientVisits()),
                new BillingDocumentResponse.Car(document.getPlateNumber(), document.getVin(), document.getCar(),
                        document.getManufactureYear(), document.getMileage(), document.getFuelType(),
                        document.getEngineVolume(), document.getEnginePower()),
                new BillingDocumentResponse.Visit(document.getComplaint(), document.getBayName(),
                        document.getArrivedAt(), document.getInspector(), document.getReadyBy()),
                document.getLaborRate(),
                document.getLaborHours(),
                document.getLaborTotal(),
                document.getPartsTotal(),
                document.getSubtotal(),
                document.getDiscountPercent(),
                document.getDiscountAmount(),
                document.getBonusPointsSpent(),
                document.getBonusPointsEarned(),
                document.getWarrantyAmount(),
                document.getTotal(),
                document.getPrepaymentRequired(),
                document.getPrepaidAmount(),
                document.getPaidAmount(),
                document.getAmountDue().max(BigDecimal.ZERO),
                document.getRefundDue(),
                document.getCurrency(),
                document.getIssuedAt(),
                document.getPaidAt(),
                lines,
                payments.stream().map(this::toPayment).toList());
    }

    public BillingDocumentResponse toSummary(BillingDocument document) {
        return toResponse(document, List.of());
    }

    private BillingLineResponse toLine(int lineNo, BillingLine line) {
        return new BillingLineResponse(lineNo, line.getType(), line.getReference(), line.getDescription(),
                line.getDetails(), line.getQuantity(), line.getUnitPrice(), line.getAmount(), line.isCharged(),
                line.isWarranty(), line.getNote());
    }

    private PaymentResponse toPayment(Payment payment) {
        return new PaymentResponse(payment.getId(), payment.getAmount(), payment.getMethod(), payment.getPaidAt());
    }
}
