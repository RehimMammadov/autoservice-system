package com.autoservice.common.event.parts;

public record PartLine(
        String partNumber,
        int quantity
) {
}