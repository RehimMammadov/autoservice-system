package com.autoservice.parts.dto.response;

public record SupplierResponse(
        Long id,
        String name,
        String phone,
        String email,
        Integer deliveryDays,
        boolean active
) {
}
