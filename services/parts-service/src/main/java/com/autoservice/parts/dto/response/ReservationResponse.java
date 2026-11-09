package com.autoservice.parts.dto.response;

import com.autoservice.parts.model.ReservationStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record ReservationResponse(
        Long id,
        Long visitId,
        Long inspectionId,
        ReservationStatus status,
        BigDecimal reservedTotal,
        Instant createdAt,
        Instant updatedAt,
        List<ReservationLineResponse> lines
) {
}
