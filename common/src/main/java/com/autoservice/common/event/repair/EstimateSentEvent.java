package com.autoservice.common.event.repair;

import com.autoservice.common.event.DomainEvent;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record EstimateSentEvent(
        UUID eventId,
        String correlationId,
        Instant occurredAt,
        Long visitId,
        Long inspectionId,
        BigDecimal laborHours,
        int partLines
) implements DomainEvent {

    public static EstimateSentEvent of(String correlationId, Long visitId, Long inspectionId, BigDecimal laborHours,
                                       int partLines) {
        return new EstimateSentEvent(UUID.randomUUID(), correlationId, Instant.now(), visitId, inspectionId,
                laborHours, partLines);
    }
}
