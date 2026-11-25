package com.autoservice.common.event.parts;

import java.math.BigDecimal;

public record PricedPartLine(
        String partNumber,
        String partName,
        int quantity,
        BigDecimal unitPrice
) {
}
