package com.autoservice.parts.dto.response;

import com.autoservice.common.model.PartCategory;
import com.autoservice.common.model.PartGroup;

import java.math.BigDecimal;
import java.time.Instant;

public record SparePartResponse(
        Long id,
        String partNumber,
        String name,
        PartGroup group,
        String groupLabel,
        PartCategory category,
        String categoryLabel,
        String brand,
        Long supplierId,
        String supplierName,
        BigDecimal price,
        Integer stockQuantity,
        Integer reservedQuantity,
        int availableQuantity,
        Integer minStockLevel,
        Integer reorderQuantity,
        boolean lowStock,
        int orderedQuantity,
        Instant updatedAt
) {

    public SparePartResponse withOrderedQuantity(int ordered) {
        return new SparePartResponse(id, partNumber, name, group, groupLabel, category, categoryLabel, brand,
                supplierId, supplierName, price, stockQuantity, reservedQuantity, availableQuantity, minStockLevel,
                reorderQuantity, lowStock, ordered, updatedAt);
    }
}
