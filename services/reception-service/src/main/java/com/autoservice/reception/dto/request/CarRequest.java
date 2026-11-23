package com.autoservice.reception.dto.request;

import com.autoservice.common.model.FuelType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record CarRequest(

        @NotBlank
        @Pattern(regexp = "^[A-Za-z0-9-]{4,12}$", message = "must be 4-12 letters, digits or dashes")
        String plateNumber,

        @NotBlank
        @Pattern(regexp = "^[A-HJ-NPR-Za-hj-npr-z0-9]{17}$", message = "must be 17 characters without I, O, Q")
        String vin,

        @NotBlank
        @Size(max = 50)
        String brand,

        @NotBlank
        @Size(max = 50)
        String model,

        @Min(1950)
        @Max(2100)
        Integer manufactureYear,

        @NotNull
        @PositiveOrZero
        Integer mileage,

        @NotNull
        FuelType fuelType,

        @DecimalMin("0.6")
        @DecimalMax("8.0")
        @Digits(integer = 1, fraction = 1)
        @Schema(description = "Engine volume in liters, empty for ELECTRIC")
        BigDecimal engineVolume,

        @NotNull
        @Min(40)
        @Max(1500)
        @Schema(description = "Engine power in horsepower")
        Integer enginePower,

        @Schema(description = "Engine oil change interval: 5000, 7500 or 10000 km; new cars get 10000 when empty",
                example = "7500")
        Integer oilIntervalKm,

        @Size(max = 7)
        @Schema(description = "Optional last done mileage of maintenance works done outside the service")
        List<@Valid MaintenanceRecordRequest> lastDone
) {

    @AssertTrue(message = "engineVolume is required for PETROL, DIESEL and HYBRID and must be empty for ELECTRIC")
    @Schema(hidden = true)
    public boolean isEngineVolumeConsistent() {
        if (fuelType == null) {
            return true;
        }
        return fuelType.hasCombustionEngine() == (engineVolume != null);
    }

    @AssertTrue(message = "oilIntervalKm must be 5000, 7500 or 10000")
    @Schema(hidden = true)
    public boolean isOilIntervalSupported() {
        return oilIntervalKm == null || OilIntervals.SUPPORTED.contains(oilIntervalKm);
    }

    @AssertTrue(message = "last done mileage cannot be higher than the current mileage")
    @Schema(hidden = true)
    public boolean isLastDoneConsistent() {
        return mileage == null || lastDoneOrEmpty().stream()
                .allMatch(record -> record.mileage() == null || record.mileage() <= mileage);
    }

    public List<MaintenanceRecordRequest> lastDoneOrEmpty() {
        return lastDone == null ? List.of() : lastDone;
    }
}
