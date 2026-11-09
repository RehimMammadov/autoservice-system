package com.autoservice.parts.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record SparePartRequest(

        @NotBlank
        @Pattern(regexp = "^[A-Za-z0-9-]{3,30}$", message = "must be 3-30 letters, digits or dashes")
        String partNumber,

        @NotBlank
        @Size(max = 100)
        String name,

        @NotNull
        @DecimalMin("0.00")
        @DecimalMax("99999999.99")
        @Digits(integer = 8, fraction = 2)
        BigDecimal price,

        @NotNull
        @PositiveOrZero
        @Max(100000)
        Integer stockQuantity,

        @PositiveOrZero
        @Max(100000)
        @Schema(description = "Auto-reorder starts when available quantity drops below this level, default 0")
        Integer minStockLevel,

        @Positive
        @Max(100000)
        @Schema(description = "Minimal quantity of an automatic supplier order, default 10")
        Integer reorderQuantity
) {
}
