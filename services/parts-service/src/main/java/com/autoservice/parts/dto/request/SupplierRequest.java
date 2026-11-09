package com.autoservice.parts.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record SupplierRequest(

        @NotBlank
        @Size(max = 100)
        String name,

        @Pattern(regexp = "^\\+?[0-9]{7,15}$", message = "must be 7-15 digits, optionally starting with +")
        String phone,

        @Email
        @Size(max = 100)
        String email,

        @NotNull
        @PositiveOrZero
        @Max(90)
        Integer deliveryDays,

        Boolean active
) {
}
