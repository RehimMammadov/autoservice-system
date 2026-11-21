package com.autoservice.reception.dto.response;

import com.autoservice.reception.model.MaintenanceItem;
import com.autoservice.reception.model.MaintenanceSource;
import com.autoservice.reception.model.MaintenanceStatus;

import java.time.LocalDate;

public record MaintenanceItemResponse(
        MaintenanceItem item,
        String title,
        String workCode,
        MaintenanceStatus status,
        MaintenanceSource source,
        Integer lastMileage,
        LocalDate lastDate,
        Long lastVisitId,
        Integer intervalKm,
        Integer nextMileage,
        LocalDate nextDate,
        Integer remainingKm,
        String reason,
        String note
) {
}
