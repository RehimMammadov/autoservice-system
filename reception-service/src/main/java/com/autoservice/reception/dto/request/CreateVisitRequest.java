package com.autoservice.reception.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateVisitRequest(

        @NotNull
        @Valid
        ClientRequest client,

        @NotNull
        @Valid
        CarRequest car,

        @NotBlank
        @Size(max = 500)
        String complaint
) {
}
