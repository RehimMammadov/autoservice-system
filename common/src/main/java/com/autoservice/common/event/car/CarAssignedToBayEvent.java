package com.autoservice.common.event.car;

import com.autoservice.common.event.DomainEvent;

import java.time.Instant;
import java.util.UUID;

public record CarAssignedToBayEvent(
        UUID eventId,
        String correlationId,
        Instant occurredAt,
        Long visitId,
        String plateNumber,
        Long bayId,
        String bayName
) implements DomainEvent {

    public static CarAssignedToBayEvent of(String correlationId, Long visitId, String plateNumber,
                                           Long bayId, String bayName) {
        return new CarAssignedToBayEvent(UUID.randomUUID(), correlationId, Instant.now(), visitId,
                plateNumber, bayId, bayName);
    }
}