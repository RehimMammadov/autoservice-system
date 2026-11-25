package com.autoservice.reception.dto.response;

import com.autoservice.common.model.VisitStatus;

import java.time.Instant;

public record CarSummaryResponse(
        CarResponse car,
        String ownerPhone,
        long visits,
        Instant lastVisitAt,
        VisitStatus lastVisitStatus
) {
}
