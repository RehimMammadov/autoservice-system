package com.autoservice.reception.dto.response;

public record CarResponse(
        Long id,
        String plateNumber,
        String vin,
        String brand,
        String model,
        Integer manufactureYear,
        Integer mileage,
        Long ownerId,
        String ownerName
) {
}
