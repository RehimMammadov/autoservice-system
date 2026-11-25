package com.autoservice.reception.dto.response;

import com.autoservice.common.model.VisitStatus;
import com.autoservice.common.model.VisitType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record VisitResponse(
        Long id,
        VisitStatus status,
        VisitType visitType,
        Integer queuePosition,
        String complaint,
        String reason,
        List<VisitWorkResponse> works,
        Integer mileage,
        Instant arrivedAt,
        Instant releasedAt,
        String cancelReason,
        Instant estimatedReadyAt,
        boolean paymentRequired,
        boolean paid,
        String invoiceNumber,
        String invoiceStatus,
        BigDecimal amountDue,
        Long clientId,
        String clientName,
        String clientPhone,
        Long carId,
        String plateNumber,
        String brand,
        String model,
        Long bayId,
        String bayName,
        Instant bayAssignedAt
) {

    public VisitResponse withQueuePosition(Integer position) {
        return new VisitResponse(id, status, visitType, position, complaint, reason, works, mileage, arrivedAt,
                releasedAt, cancelReason, estimatedReadyAt, paymentRequired, paid, invoiceNumber, invoiceStatus,
                amountDue, clientId, clientName, clientPhone, carId, plateNumber, brand, model, bayId, bayName,
                bayAssignedAt);
    }
}
