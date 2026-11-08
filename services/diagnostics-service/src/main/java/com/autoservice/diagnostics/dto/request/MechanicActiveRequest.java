package com.autoservice.diagnostics.dto.request;

import jakarta.validation.constraints.NotNull;

public record MechanicActiveRequest(

        @NotNull
        Boolean active
) {
}
