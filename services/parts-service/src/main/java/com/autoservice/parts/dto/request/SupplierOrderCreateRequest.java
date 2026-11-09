package com.autoservice.parts.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record SupplierOrderCreateRequest(

        @NotNull
        Long partId,

        @NotNull
        @Positive
        @Max(10000)
        Integer quantity,

        @Schema(description = "Empty means the cheapest active supplier")
        Long supplierId
) {
}
