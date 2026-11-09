package com.autoservice.common.event.parts;

import com.autoservice.common.event.DomainEvent;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PartsUnavailableEvent(
        UUID eventId,
        String correlationId,
        Instant occurredAt,
        Long visitId,
        Long reservationId,
        List<PricedPartLine> reservedParts,
        List<PricedPartLine> missingParts
) implements DomainEvent {

    public static PartsUnavailableEvent of(String correlationId, Long visitId, Long reservationId,
                                           List<PricedPartLine> reservedParts, List<PricedPartLine> missingParts) {
        return new PartsUnavailableEvent(UUID.randomUUID(), correlationId, Instant.now(), visitId, reservationId,
                List.copyOf(reservedParts), List.copyOf(missingParts));
    }
}
