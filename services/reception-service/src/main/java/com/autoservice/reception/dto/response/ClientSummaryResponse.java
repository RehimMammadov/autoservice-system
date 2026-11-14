package com.autoservice.reception.dto.response;

import java.time.Instant;
import java.util.List;

public record ClientSummaryResponse(
        Long id,
        String fullName,
        String phone,
        String email,
        Instant createdAt,
        List<CarBrief> cars,
        long visits,
        Instant lastVisitAt
) {

    public record CarBrief(Long id, String plateNumber, String brand, String model) {
    }
}
