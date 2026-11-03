package com.autoservice.common.event.car;

import com.autoservice.common.event.DomainEvent;

import java.time.Instant;
import java.util.UUID;

public record CarReleasedEvent(
        UUID eventId,
        String correlationId,
        Instant occurredAt,
        Long visitId,
        String plateNumber,
        Long bayId
) implements DomainEvent {

    public static CarReleasedEvent of(String correlationId, Long visitId, String plateNumber, Long bayId) {
        return new CarReleasedEvent(UUID.randomUUID(), correlationId, Instant.now(), visitId, plateNumber, bayId);
    }
}