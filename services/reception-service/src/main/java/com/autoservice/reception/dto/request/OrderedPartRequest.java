package com.autoservice.reception.dto.request;

import com.autoservice.common.model.PartCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record OrderedPartRequest(

        @NotNull
        @Schema(example = "ENGINE_OIL")
        PartCategory category,

        @NotBlank
        @Size(max = 30)
        @Schema(example = "OIL-CAS-EDGE-530")
        String partNumber,

        @NotBlank
        @Size(max = 100)
        @Schema(example = "Castrol EDGE 5W-30, 4 L")
        String partName,

        @Min(1)
        @Max(20)
        @Schema(description = "Default is the quantity of the catalog slot")
        Integer quantity
) {
}
