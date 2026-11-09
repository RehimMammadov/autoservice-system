package com.autoservice.common.event.car;

import com.autoservice.common.event.DomainEvent;
import com.autoservice.common.model.FuelType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CarArrivedEvent(
        UUID eventId,
        String correlationId,
        Instant occurredAt,
        Long visitId,
        Long clientId,
        String clientName,
        String clientPhone,
        String clientEmail,
        long clientVisitCount,
        String plateNumber,
        String vin,
        String brand,
        String model,
        Integer manufactureYear,
        Integer mileage,
        FuelType fuelType,
        BigDecimal engineVolume,
        Integer enginePower,
        String complaint
) implements DomainEvent {

    public static CarArrivedEvent of(String correlationId, Long visitId, ClientInfo client, CarInfo car,
                                     String complaint) {
        return new CarArrivedEvent(UUID.randomUUID(), correlationId, Instant.now(), visitId,
                client.id(), client.fullName(), client.phone(), client.email(), client.visitCount(),
                car.plateNumber(), car.vin(), car.brand(), car.model(), car.manufactureYear(), car.mileage(),
                car.fuelType(), car.engineVolume(), car.enginePower(), complaint);
    }

    public record ClientInfo(Long id, String fullName, String phone, String email, long visitCount) {
    }

    public record CarInfo(String plateNumber, String vin, String brand, String model, Integer manufactureYear,
                          Integer mileage, FuelType fuelType, BigDecimal engineVolume, Integer enginePower) {
    }
}
