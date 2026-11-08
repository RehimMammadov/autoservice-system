package com.autoservice.common.event.car;

import com.autoservice.common.event.DomainEvent;

import java.time.Instant;
import java.util.UUID;

public record VisitCancelledEvent(
        UUID eventId,
        String correlationId,
        Instant occurredAt,
        Long visitId,
        String plateNumber,
        Long bayId,
        String reason
) implements DomainEvent {

    public static VisitCancelledEvent of(String correlationId, Long visitId, String plateNumber,
                                         Long bayId, String reason) {
        return new VisitCancelledEvent(UUID.randomUUID(), correlationId, Instant.now(), visitId,
                plateNumber, bayId, reason);
    }
}
