package com.autoservice.billing.dto.response;

import com.autoservice.billing.model.LineType;

import java.math.BigDecimal;

public record BillingLineResponse(
        int lineNo,
        LineType type,
        String reference,
        String description,
        String details,
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal amount,
        boolean charged,
        boolean warranty,
        String note
) {
}
