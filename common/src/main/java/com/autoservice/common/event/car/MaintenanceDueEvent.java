package com.autoservice.common.event.car;

import com.autoservice.common.event.DomainEvent;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record MaintenanceDueEvent(
        UUID eventId,
        String correlationId,
        Instant occurredAt,
        Long visitId,
        Long carId,
        String plateNumber,
        String brand,
        String model,
        Integer mileage,
        Long clientId,
        String clientName,
        String clientPhone,
        String clientEmail,
        List<DueItem> items
) implements DomainEvent {

    public static MaintenanceDueEvent of(String correlationId, Long visitId, CarInfo car, ClientInfo client,
                                         List<DueItem> items) {
        return new MaintenanceDueEvent(UUID.randomUUID(), correlationId, Instant.now(), visitId, car.id(),
                car.plateNumber(), car.brand(), car.model(), car.mileage(), client.id(), client.fullName(),
                client.phone(), client.email(), List.copyOf(items));
    }

    public List<DueItem> itemsOrEmpty() {
        return items == null ? List.of() : items;
    }

    public record CarInfo(Long id, String plateNumber, String brand, String model, Integer mileage) {
    }

    public record ClientInfo(Long id, String fullName, String phone, String email) {
    }

    public record DueItem(String item, String title, String status, Integer lastMileage, Integer nextMileage,
                          LocalDate nextDate, String reason) {

        public boolean overdue() {
            return "DUE".equals(status);
        }
    }
}
