package com.autoservice.parts.dto.response;

import com.autoservice.parts.model.LineStatus;

import java.math.BigDecimal;

public record ReservationLineResponse(
        String partNumber,
        String partName,
        Integer quantity,
        BigDecimal unitPrice,
        BigDecimal amount,
        LineStatus status
) {
}
