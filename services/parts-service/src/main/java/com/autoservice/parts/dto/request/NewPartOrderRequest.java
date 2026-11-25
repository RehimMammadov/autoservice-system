package com.autoservice.parts.dto.request;

import com.autoservice.common.model.PartCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record NewPartOrderRequest(

        @NotBlank
        @Pattern(regexp = "^[A-Za-z0-9-]{3,30}$", message = "must be 3-30 letters, digits or dashes")
        String partNumber,

        @NotBlank
        @Size(max = 100)
        String name,

        @NotNull
        PartCategory category,

        @Size(max = 50)
        String brand,

        @NotNull
        @DecimalMin("0.00")
        @DecimalMax("99999999.99")
        @Digits(integer = 8, fraction = 2)
        @Schema(description = "Price the service sells the part for")
        BigDecimal price,

        @NotNull
        Long supplierId,

        @NotNull
        @Positive
        @Max(10000)
        Integer quantity,

        @DecimalMin("0.00")
        @DecimalMax("99999999.99")
        @Digits(integer = 8, fraction = 2)
        @Schema(description = "Purchase price per unit, default 75% of the price")
        BigDecimal unitPrice
) {

    public SparePartRequest toPartRequest() {
        return new SparePartRequest(partNumber, name, category, brand, supplierId, unitPrice, price, 0, 0, null);
    }
}
