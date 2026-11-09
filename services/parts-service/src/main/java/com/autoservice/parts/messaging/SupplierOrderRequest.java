package com.autoservice.parts.messaging;

import com.autoservice.parts.model.OrderReason;

import java.time.Instant;
import java.util.UUID;

public record SupplierOrderRequest(
        UUID requestId,
        String correlationId,
        Instant requestedAt,
        String partNumber,
        int shortage,
        OrderReason reason
) {

    public static SupplierOrderRequest of(String correlationId, String partNumber, int shortage, OrderReason reason) {
        return new SupplierOrderRequest(UUID.randomUUID(), correlationId, Instant.now(), partNumber, shortage, reason);
    }
}
