package com.autoservice.reception.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record CarRequest(

        @NotBlank
        @Pattern(regexp = "^[A-Za-z0-9-]{4,12}$", message = "must be 4-12 letters, digits or dashes")
        String plateNumber,

        @NotBlank
        @Pattern(regexp = "^[A-HJ-NPR-Za-hj-npr-z0-9]{17}$", message = "must be 17 characters without I, O, Q")
        String vin,

        @NotBlank
        @Size(max = 50)
        String brand,

        @NotBlank
        @Size(max = 50)
        String model,

        @Min(1950)
        @Max(2100)
        Integer manufactureYear,

        @NotNull
        @PositiveOrZero
        Integer mileage
) {
}
