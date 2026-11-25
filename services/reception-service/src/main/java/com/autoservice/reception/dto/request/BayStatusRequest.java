package com.autoservice.reception.dto.request;

import com.autoservice.reception.model.BayStatus;
import jakarta.validation.constraints.NotNull;

public record BayStatusRequest(

        @NotNull
        BayStatus status
) {
}
