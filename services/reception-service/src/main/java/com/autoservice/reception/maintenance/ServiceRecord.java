package com.autoservice.reception.maintenance;

import com.autoservice.reception.model.MaintenanceItem;
import com.autoservice.reception.model.MaintenanceSource;

import java.time.LocalDate;

public record ServiceRecord(
        MaintenanceItem item,
        int mileage,
        LocalDate date,
        Long visitId,
        MaintenanceSource source,
        boolean oilFilterReplaced
) {
}
