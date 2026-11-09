package com.autoservice.parts.dto.response;

import com.autoservice.parts.model.OrderReason;
import com.autoservice.parts.model.SupplierOrderStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record SupplierOrderResponse(
        Long id,
        Long partId,
        String partNumber,
        String partName,
        Long supplierId,
        String supplierName,
        Integer quantity,
        BigDecimal unitPrice,
        BigDecimal total,
        OrderReason reason,
        SupplierOrderStatus status,
        Instant expectedAt,
        Instant deliveredAt,
        Instant createdAt
) {
}
