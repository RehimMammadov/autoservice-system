package com.autoservice.parts.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PartRequestRejectRequest(

        @NotBlank
        @Size(max = 300)
        String reason
) {
}
