package com.autoservice.billing.dto.response;

import com.autoservice.billing.model.PaymentMethod;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentResponse(
        Long id,
        BigDecimal amount,
        PaymentMethod method,
        Instant paidAt
) {
}
