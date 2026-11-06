package com.autoservice.reception.dto.response;

import com.autoservice.reception.model.BayStatus;

import java.time.Instant;

public record BayResponse(
        Long id,
        String name,
        BayStatus status,
        Long visitId,
        String plateNumber,
        Instant occupiedSince
) {
}
