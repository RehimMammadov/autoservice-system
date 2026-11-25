package com.autoservice.parts.dto.response;

import com.autoservice.parts.model.PartRequestStatus;
import com.autoservice.parts.model.SupplierOrderStatus;

import java.time.Instant;

public record PartRequestResponse(
        Long id,
        Long visitId,
        String plateNumber,
        Long partId,
        String partNumber,
        String partName,
        boolean inCatalog,
        Integer availableQuantity,
        Integer quantity,
        String comment,
        String requestedBy,
        PartRequestStatus status,
        Long supplierOrderId,
        SupplierOrderStatus supplierOrderStatus,
        Instant expectedAt,
        String rejectReason,
        String handledBy,
        Instant createdAt,
        Instant orderedAt,
        Instant receivedAt,
        Instant closedAt
) {
}
