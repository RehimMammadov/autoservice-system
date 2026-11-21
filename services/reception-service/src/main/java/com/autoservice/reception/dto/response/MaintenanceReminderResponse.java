package com.autoservice.reception.dto.response;

import com.autoservice.reception.model.MaintenanceItem;
import com.autoservice.reception.model.MaintenanceStatus;

import java.time.Instant;

public record MaintenanceReminderResponse(
        Long visitId,
        MaintenanceItem item,
        MaintenanceStatus status,
        Integer carMileage,
        Instant sentAt
) {
}
