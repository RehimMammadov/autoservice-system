package com.autoservice.common.event.car;

import com.autoservice.common.event.DomainEvent;
import com.autoservice.common.model.FuelType;
import com.autoservice.common.model.Specialization;
import com.autoservice.common.model.VisitType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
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
        String complaint,
        VisitType visitType,
        List<OrderedWork> works
) implements DomainEvent {

    public static CarArrivedEvent of(String correlationId, Long visitId, ClientInfo client, CarInfo car,
                                     String complaint, VisitType visitType, List<OrderedWork> works) {
        return new CarArrivedEvent(UUID.randomUUID(), correlationId, Instant.now(), visitId,
                client.id(), client.fullName(), client.phone(), client.email(), client.visitCount(),
                car.plateNumber(), car.vin(), car.brand(), car.model(), car.manufactureYear(), car.mileage(),
                car.fuelType(), car.engineVolume(), car.enginePower(), complaint, visitType, List.copyOf(works));
    }

    public VisitType visitTypeOrDefault() {
        return visitType == null ? VisitType.REPAIR : visitType;
    }

    public List<OrderedWork> worksOrEmpty() {
        return works == null ? List.of() : works;
    }

    public record ClientInfo(Long id, String fullName, String phone, String email, long visitCount) {
    }

    public record CarInfo(String plateNumber, String vin, String brand, String model, Integer manufactureYear,
                          Integer mileage, FuelType fuelType, BigDecimal engineVolume, Integer enginePower) {
    }

    public record OrderedWork(String code, String title, Specialization category, BigDecimal laborHours,
                              List<OrderedPart> parts) {
    }

    public record OrderedPart(String partNumber, String partName, int quantity) {
    }
}
