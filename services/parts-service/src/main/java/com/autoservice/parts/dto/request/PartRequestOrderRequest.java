package com.autoservice.parts.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record PartRequestOrderRequest(

        @NotNull
        @Positive
        Long supplierOrderId
) {
}
