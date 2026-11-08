package com.autoservice.diagnostics.dto.request;

import com.autoservice.common.model.Specialization;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record MechanicRequest(

        @NotBlank
        @Size(max = 100)
        String fullName,

        @NotNull
        Specialization specialization
) {
}
