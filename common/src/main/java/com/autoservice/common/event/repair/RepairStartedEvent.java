package com.autoservice.common.event.repair;

import com.autoservice.common.event.DomainEvent;

import java.time.Instant;
import java.util.UUID;

public record RepairStartedEvent(
        UUID eventId,
        String correlationId,
        Instant occurredAt,
        Long visitId,
        Long mechanicId,
        Instant estimatedCompletion
) implements DomainEvent {

    public static RepairStartedEvent of(String correlationId, Long visitId, Long mechanicId,
                                        Instant estimatedCompletion) {
        return new RepairStartedEvent(UUID.randomUUID(), correlationId, Instant.now(), visitId,
                mechanicId, estimatedCompletion);
    }
}