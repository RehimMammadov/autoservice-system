package com.autoservice.common.event.repair;

import com.autoservice.common.event.DomainEvent;

import java.time.Instant;
import java.util.UUID;

public record RepairCompletedEvent(
        UUID eventId,
        String correlationId,
        Instant occurredAt,
        Long visitId,
        Long mechanicId
) implements DomainEvent {

    public static RepairCompletedEvent of(String correlationId, Long visitId, Long mechanicId) {
        return new RepairCompletedEvent(UUID.randomUUID(), correlationId, Instant.now(), visitId, mechanicId);
    }
}