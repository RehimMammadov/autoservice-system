package com.autoservice.reception.dto.response;

import com.autoservice.common.model.FuelType;

import java.math.BigDecimal;

public record CarResponse(
        Long id,
        String plateNumber,
        String vin,
        String brand,
        String model,
        Integer manufactureYear,
        Integer mileage,
        FuelType fuelType,
        BigDecimal engineVolume,
        Integer enginePower,
        Integer oilIntervalKm,
        Long ownerId,
        String ownerName
) {
}
