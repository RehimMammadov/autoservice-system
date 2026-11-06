package com.autoservice.reception.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CancelVisitRequest(

        @NotBlank
        @Size(max = 300)
        String reason
) {
}
