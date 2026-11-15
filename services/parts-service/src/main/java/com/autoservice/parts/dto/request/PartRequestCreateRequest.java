package com.autoservice.parts.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record PartRequestCreateRequest(

        @NotNull
        @Positive
        Long visitId,

        @Size(max = 12)
        @Schema(example = "77-SV-021")
        String plateNumber,

        @Schema(description = "Part from the catalog; empty when the part is not in the catalog yet")
        Long partId,

        @Size(max = 100)
        @Schema(description = "Required when partId is empty", example = "Engine mount, front")
        String partName,

        @NotNull
        @Positive
        @Max(100)
        Integer quantity,

        @Size(max = 300)
        String comment
) {
}
