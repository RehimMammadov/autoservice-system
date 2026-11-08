package com.autoservice.diagnostics.dto.request;

import jakarta.validation.constraints.NotNull;

public record FaultDecisionRequest(

        @NotNull
        Long faultId,

        @NotNull
        Boolean approved
) {
}
