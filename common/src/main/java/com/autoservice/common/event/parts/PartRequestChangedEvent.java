package com.autoservice.common.event.parts;

import com.autoservice.common.event.DomainEvent;

import java.time.Instant;
import java.util.UUID;

public record PartRequestChangedEvent(
        UUID eventId,
        String correlationId,
        Instant occurredAt,
        Long visitId,
        Long requestId,
        String status,
        String partName,
        int quantity,
        String plateNumber,
        String requestedBy,
        String reason,
        Long openSupplierOrderId,
        boolean closedByInspection
) implements DomainEvent {

    public static PartRequestChangedEvent of(String correlationId, Long visitId, Long requestId, String status,
                                             String partName, int quantity, String plateNumber, String requestedBy,
                                             String reason, Long openSupplierOrderId, boolean closedByInspection) {
        return new PartRequestChangedEvent(UUID.randomUUID(), correlationId, Instant.now(), visitId, requestId,
                status, partName, quantity, plateNumber, requestedBy, reason, openSupplierOrderId, closedByInspection);
    }
}
