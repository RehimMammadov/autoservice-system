package com.autoservice.common.event.parts;

import com.autoservice.common.event.DomainEvent;

import java.time.Instant;
import java.util.UUID;

public record SupplierOrderPlacedEvent(
        UUID eventId,
        String correlationId,
        Instant occurredAt,
        Long visitId,
        Long orderId,
        String partNumber,
        String partName,
        int quantity,
        String supplierName,
        String reason,
        Instant expectedAt
) implements DomainEvent {

    public static SupplierOrderPlacedEvent of(String correlationId, Long orderId, String partNumber, String partName,
                                              int quantity, String supplierName, String reason, Instant expectedAt) {
        return new SupplierOrderPlacedEvent(UUID.randomUUID(), correlationId, Instant.now(), null, orderId,
                partNumber, partName, quantity, supplierName, reason, expectedAt);
    }
}
