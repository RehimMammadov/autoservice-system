package com.autoservice.common.event.car;

import com.autoservice.common.event.DomainEvent;

import java.time.Instant;
import java.util.UUID;

public record CarArrivedEvent(
        UUID eventId,
        String correlationId,
        Instant occurredAt,
        Long visitId,
        Long clientId,
        String plateNumber,
        String vin,
        String brand,
        String model,
        Integer mileage,
        String complaint
) implements DomainEvent {

    public static CarArrivedEvent of(String correlationId, Long visitId, Long clientId, String plateNumber,
                                     String vin, String brand, String model, Integer mileage, String complaint) {
        return new CarArrivedEvent(UUID.randomUUID(), correlationId, Instant.now(), visitId, clientId,
                plateNumber, vin, brand, model, mileage, complaint);
    }
}