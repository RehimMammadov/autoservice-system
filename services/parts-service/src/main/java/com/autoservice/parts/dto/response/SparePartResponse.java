package com.autoservice.parts.dto.response;

import java.math.BigDecimal;
import java.time.Instant;

public record SparePartResponse(
        Long id,
        String partNumber,
        String name,
        BigDecimal price,
        Integer stockQuantity,
        Integer reservedQuantity,
        int availableQuantity,
        Integer minStockLevel,
        Integer reorderQuantity,
        boolean lowStock,
        Instant updatedAt
) {
}
