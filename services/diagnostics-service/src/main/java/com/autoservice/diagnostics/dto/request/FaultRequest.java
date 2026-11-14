package com.autoservice.diagnostics.dto.request;

import com.autoservice.common.model.FaultPriority;
import com.autoservice.common.model.PartCategory;
import com.autoservice.common.model.PartGroup;
import com.autoservice.common.model.Specialization;
import io.swagger.v3.oas.annotations.media.Schema;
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

        @Schema(description = "Mechanic specialization, taken from partGroup when partGroup is set")
        Specialization category,

        @Schema(example = "BRAKES")
        PartGroup partGroup,

        @Schema(example = "BRAKE_PADS")
        PartCategory partCategory,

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
