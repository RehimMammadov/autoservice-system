package com.autoservice.common.event.parts;

import com.autoservice.common.event.DomainEvent;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PartsReservedEvent(
        UUID eventId,
        String correlationId,
        Instant occurredAt,
        Long visitId,
        Long reservationId,
        List<PricedPartLine> parts
) implements DomainEvent {

    public static PartsReservedEvent of(String correlationId, Long visitId, Long reservationId,
                                        List<PricedPartLine> parts) {
        return new PartsReservedEvent(UUID.randomUUID(), correlationId, Instant.now(), visitId, reservationId,
                List.copyOf(parts));
    }
}
