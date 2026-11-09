package com.autoservice.common.event.parts;

import com.autoservice.common.event.DomainEvent;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PartsConsumedEvent(
        UUID eventId,
        String correlationId,
        Instant occurredAt,
        Long visitId,
        Long reservationId,
        List<PricedPartLine> consumedParts
) implements DomainEvent {

    public static PartsConsumedEvent of(String correlationId, Long visitId, Long reservationId,
                                        List<PricedPartLine> consumedParts) {
        return new PartsConsumedEvent(UUID.randomUUID(), correlationId, Instant.now(), visitId, reservationId,
                List.copyOf(consumedParts));
    }
}
