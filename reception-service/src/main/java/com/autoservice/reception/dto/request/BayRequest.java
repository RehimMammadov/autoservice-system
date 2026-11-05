package com.autoservice.reception.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BayRequest(

        @NotBlank
        @Size(max = 50)
        String name
) {
}
