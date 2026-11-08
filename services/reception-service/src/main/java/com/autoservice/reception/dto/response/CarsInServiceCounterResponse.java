package com.autoservice.reception.dto.response;

import java.time.Instant;

public record CarsInServiceCounterResponse(
        long inService,
        long inBays,
        long waiting,
        long freeBays,
        long outOfServiceBays,
        long totalBays,
        Instant updatedAt
) {
}
