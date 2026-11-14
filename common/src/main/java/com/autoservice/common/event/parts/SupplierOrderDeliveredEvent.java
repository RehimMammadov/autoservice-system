package com.autoservice.common.event.parts;

import com.autoservice.common.event.DomainEvent;

import java.time.Instant;
import java.util.UUID;

public record SupplierOrderDeliveredEvent(
        UUID eventId,
        String correlationId,
        Instant occurredAt,
        Long visitId,
        Long orderId,
        String partNumber,
        String partName,
        int quantity,
        String supplierName,
        int stockQuantity,
        int availableQuantity
) implements DomainEvent {

    public static SupplierOrderDeliveredEvent of(String correlationId, Long orderId, String partNumber,
                                                 String partName, int quantity, String supplierName,
                                                 int stockQuantity, int availableQuantity) {
        return new SupplierOrderDeliveredEvent(UUID.randomUUID(), correlationId, Instant.now(), null, orderId,
                partNumber, partName, quantity, supplierName, stockQuantity, availableQuantity);
    }
}
