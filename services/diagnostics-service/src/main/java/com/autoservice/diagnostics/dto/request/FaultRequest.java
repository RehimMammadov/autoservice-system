package com.autoservice.diagnostics.dto.request;

import com.autoservice.common.model.FaultPriority;
import com.autoservice.common.model.Specialization;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record FaultRequest(

        @NotBlank
        @Size(max = 150)
        String title,

        @Size(max = 1000)
        String description,

        @NotNull
        Specialization category,

        @NotNull
        FaultPriority priority,

        @NotNull
        @DecimalMin(value = "0.25")
        @DecimalMax(value = "99.99")
        @Digits(integer = 2, fraction = 2)
        BigDecimal laborHours,

        @Size(max = 20)
        List<@Valid FaultPartRequest> parts
) {
}
