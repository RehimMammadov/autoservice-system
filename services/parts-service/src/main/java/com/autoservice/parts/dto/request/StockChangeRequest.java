package com.autoservice.parts.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record StockChangeRequest(

        @NotNull
        @Min(-100000)
        @Max(100000)
        @Schema(description = "Positive value adds stock (delivery), negative writes it off", example = "10")
        Integer delta
) {
}
