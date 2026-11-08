package com.autoservice.diagnostics.dto.request;

import com.autoservice.common.model.Specialization;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateInspectionRequest(

        @NotNull
        @Positive
        Long visitId,

        @NotBlank
        @Pattern(regexp = "^[A-Za-z0-9-]{4,12}$", message = "must be 4-12 letters, digits or dashes")
        String plateNumber,

        @NotBlank
        @Size(max = 500)
        String complaint,

        Specialization specialization
) {
}
