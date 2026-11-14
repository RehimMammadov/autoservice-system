package com.autoservice.reception.dto.response;

import java.time.Instant;

public record PlateRecordResponse(String plateNumber, Instant assignedAt, Instant removedAt) {
}
