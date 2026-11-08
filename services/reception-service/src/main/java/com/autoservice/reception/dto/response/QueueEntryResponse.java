package com.autoservice.reception.dto.response;

import java.time.Instant;

public record QueueEntryResponse(
        int position,
        Long visitId,
        String plateNumber,
        String brand,
        String model,
        String clientName,
        String clientPhone,
        String complaint,
        Instant arrivedAt,
        long waitingMinutes
) {
}
