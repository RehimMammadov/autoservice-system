package com.autoservice.diagnostics.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record FaultPartRequest(

        @NotBlank
        @Pattern(regexp = "^[A-Za-z0-9-]{3,30}$", message = "must be 3-30 letters, digits or dashes")
        String partNumber,

        @NotBlank
        @Size(max = 100)
        String partName,

        @NotNull
        @Positive
        @Max(100)
        Integer quantity
) {
}
