package com.autoservice.diagnostics.dto.response;

public record FaultPartResponse(
        String partNumber,
        String partName,
        Integer quantity
) {
}
