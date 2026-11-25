package com.autoservice.common.event.parts;

import com.autoservice.common.command.ReleaseReason;
import com.autoservice.common.event.DomainEvent;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PartsReleasedEvent(
        UUID eventId,
        String correlationId,
        Instant occurredAt,
        Long visitId,
        Long reservationId,
        ReleaseReason reason,
        List<PricedPartLine> releasedParts
) implements DomainEvent {

    public static PartsReleasedEvent of(String correlationId, Long visitId, Long reservationId, ReleaseReason reason,
                                        List<PricedPartLine> releasedParts) {
        return new PartsReleasedEvent(UUID.randomUUID(), correlationId, Instant.now(), visitId, reservationId,
                reason, List.copyOf(releasedParts));
    }
}
