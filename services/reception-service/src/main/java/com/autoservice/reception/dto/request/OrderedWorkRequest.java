package com.autoservice.reception.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record OrderedWorkRequest(

        @NotBlank
        @Size(max = 30)
        @Schema(example = "OIL_CHANGE")
        String code,

        @Size(max = 10)
        @Schema(description = "One chosen product for every part slot of the work")
        List<@Valid OrderedPartRequest> parts
) {

    public List<OrderedPartRequest> partsOrEmpty() {
        return parts == null ? List.of() : parts;
    }
}
