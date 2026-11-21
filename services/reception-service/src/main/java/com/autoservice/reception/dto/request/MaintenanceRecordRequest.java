package com.autoservice.reception.dto.request;

import com.autoservice.reception.model.MaintenanceItem;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record MaintenanceRecordRequest(

        @NotNull
        @Schema(example = "ANTIFREEZE")
        MaintenanceItem item,

        @PositiveOrZero
        @Max(2_000_000)
        @Schema(description = "Mileage when the work was done last time, empty removes the record", example = "90000")
        Integer mileage
) {
}
