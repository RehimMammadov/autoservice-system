package com.autoservice.diagnostics.dto.request;

import com.autoservice.diagnostics.model.RepairStage;
import jakarta.validation.constraints.NotNull;

public record RepairStatusRequest(

        @NotNull
        RepairStage status
) {
}
