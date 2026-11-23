package com.autoservice.reception.dto.response;

import java.util.List;

public record CarMaintenanceResponse(
        Long carId,
        String plateNumber,
        int mileage,
        int oilIntervalKm,
        long dueCount,
        List<MaintenanceItemResponse> items,
        List<MaintenanceReminderResponse> reminders
) {
}
