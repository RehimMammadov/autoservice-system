package com.autoservice.common.event.repair;

import com.autoservice.common.event.DomainEvent;
import com.autoservice.common.event.parts.PartLine;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record EstimateApprovedEvent(
        UUID eventId,
        String correlationId,
        Instant occurredAt,
        Long visitId,
        Long inspectionId,
        List<Long> approvedFaultIds,
        List<Long> rejectedFaultIds,
        List<PartLine> approvedParts,
        List<PartLine> rejectedParts,
        BigDecimal approvedLaborHours,
        Instant estimatedCompletion
) implements DomainEvent {

    public static EstimateApprovedEvent of(String correlationId, Long visitId, Long inspectionId,
                                           List<Long> approvedFaultIds, List<Long> rejectedFaultIds,
                                           List<PartLine> approvedParts, List<PartLine> rejectedParts,
                                           BigDecimal approvedLaborHours, Instant estimatedCompletion) {
        return new EstimateApprovedEvent(UUID.randomUUID(), correlationId, Instant.now(), visitId, inspectionId,
                List.copyOf(approvedFaultIds), List.copyOf(rejectedFaultIds),
                List.copyOf(approvedParts), List.copyOf(rejectedParts),
                approvedLaborHours, estimatedCompletion);
    }

    public boolean rejectedByClient() {
        return approvedFaultIds.isEmpty();
    }
}
