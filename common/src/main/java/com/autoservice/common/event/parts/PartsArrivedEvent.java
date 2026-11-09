package com.autoservice.common.event.parts;

import com.autoservice.common.event.DomainEvent;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PartsArrivedEvent(
        UUID eventId,
        String correlationId,
        Instant occurredAt,
        Long visitId,
        Long reservationId,
        List<PricedPartLine> parts,
        boolean fullyReserved
) implements DomainEvent {

    public static PartsArrivedEvent of(String correlationId, Long visitId, Long reservationId,
                                       List<PricedPartLine> parts, boolean fullyReserved) {
        return new PartsArrivedEvent(UUID.randomUUID(), correlationId, Instant.now(), visitId, reservationId,
                List.copyOf(parts), fullyReserved);
    }
}
