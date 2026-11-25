package com.autoservice.parts.dto.response;

import java.math.BigDecimal;

public record SupplierOfferResponse(
        Long supplierId,
        String supplierName,
        boolean supplierActive,
        BigDecimal price,
        Integer deliveryDays
) {
}
