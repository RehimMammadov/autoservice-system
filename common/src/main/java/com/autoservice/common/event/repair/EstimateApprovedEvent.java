package com.autoservice.common.event.repair;

import com.autoservice.common.event.DomainEvent;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record EstimateApprovedEvent(
        UUID eventId,
        String correlationId,
        Instant occurredAt,
        Long visitId,
        List<Long> approvedFaultIds,
        List<Long> rejectedFaultIds
) implements DomainEvent {

    public static EstimateApprovedEvent of(String correlationId, Long visitId,
                                           List<Long> approvedFaultIds, List<Long> rejectedFaultIds) {
        return new EstimateApprovedEvent(UUID.randomUUID(), correlationId, Instant.now(), visitId,
                List.copyOf(approvedFaultIds), List.copyOf(rejectedFaultIds));
    }
}