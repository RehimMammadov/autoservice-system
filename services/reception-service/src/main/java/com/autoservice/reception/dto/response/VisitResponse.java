package com.autoservice.reception.dto.response;

import com.autoservice.common.model.VisitStatus;

import java.time.Instant;

public record VisitResponse(
        Long id,
        VisitStatus status,
        Integer queuePosition,
        String complaint,
        Integer mileage,
        Instant arrivedAt,
        Instant releasedAt,
        String cancelReason,
        Instant estimatedReadyAt,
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
        return new VisitResponse(id, status, position, complaint, mileage, arrivedAt, releasedAt, cancelReason,
                estimatedReadyAt, clientId, clientName, clientPhone, carId, plateNumber, brand, model, bayId, bayName, bayAssignedAt);
    }
}
