package com.autoservice.parts.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record SupplierOrderCreateRequest(

        @NotNull
        Long partId,

        @NotNull
        @Positive
        @Max(10000)
        Integer quantity,

        @Schema(description = "Empty means the cheapest active supplier; any active supplier can be chosen")
        Long supplierId,

        @DecimalMin("0.00")
        @DecimalMax("99999999.99")
        @Digits(integer = 8, fraction = 2)
        @Schema(description = "Purchase price per unit; saved as the offer of the chosen supplier")
        BigDecimal unitPrice
) {
}
