package com.autoservice.billing.dto.request;

import jakarta.validation.constraints.Positive;

public record BonusRequest(

        @Positive
        int points
) {
}
