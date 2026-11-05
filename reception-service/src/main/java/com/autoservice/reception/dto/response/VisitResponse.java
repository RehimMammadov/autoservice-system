package com.autoservice.reception.dto.response;

import com.autoservice.common.model.VisitStatus;

import java.time.Instant;

public record VisitResponse(
        Long id,
        VisitStatus status,
        String complaint,
        Integer mileage,
        Instant arrivedAt,
        Instant releasedAt,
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
}
