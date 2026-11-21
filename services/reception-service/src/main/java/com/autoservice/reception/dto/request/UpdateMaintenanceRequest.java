package com.autoservice.reception.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record UpdateMaintenanceRequest(

        @NotNull
        @Schema(description = "Engine oil change interval: 5000, 7500 or 10000 km", example = "7500")
        Integer oilIntervalKm,

        @Size(max = 7)
        @Schema(description = "Last done mileage for works done outside the service")
        List<@Valid MaintenanceRecordRequest> records
) {

    @AssertTrue(message = "oilIntervalKm must be 5000, 7500 or 10000")
    @Schema(hidden = true)
    public boolean isOilIntervalSupported() {
        return oilIntervalKm == null || OilIntervals.SUPPORTED.contains(oilIntervalKm);
    }

    public List<MaintenanceRecordRequest> recordsOrEmpty() {
        return records == null ? List.of() : records;
    }
}
