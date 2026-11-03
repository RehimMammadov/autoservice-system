package com.autoservice.common.event.repair;

import com.autoservice.common.event.DomainEvent;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record DiagnosisCompletedEvent(
        UUID eventId,
        String correlationId,
        Instant occurredAt,
        Long visitId,
        Long inspectionId,
        Long mechanicId,
        int faultCount,
        BigDecimal estimatedLaborHours
) implements DomainEvent {

    public static DiagnosisCompletedEvent of(String correlationId, Long visitId, Long inspectionId, Long mechanicId,
                                             int faultCount, BigDecimal estimatedLaborHours) {
        return new DiagnosisCompletedEvent(UUID.randomUUID(), correlationId, Instant.now(), visitId,
                inspectionId, mechanicId, faultCount, estimatedLaborHours);
    }
}