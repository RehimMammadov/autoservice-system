package com.autoservice.common.command;

import com.autoservice.common.model.FaultPriority;
import com.autoservice.common.model.FuelType;
import com.autoservice.common.model.Specialization;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record BillingDocumentCommand(
        UUID commandId,
        String correlationId,
        Instant issuedAt,
        Long visitId,
        Long inspectionId,
        Customer customer,
        Vehicle vehicle,
        String complaint,
        List<WorkItem> works,
        List<PartItem> parts
) {

    public static BillingDocumentCommand of(String correlationId, Long visitId, Long inspectionId, Customer customer,
                                            Vehicle vehicle, String complaint, List<WorkItem> works,
                                            List<PartItem> parts) {
        return new BillingDocumentCommand(UUID.randomUUID(), correlationId, Instant.now(), visitId, inspectionId,
                customer, vehicle, complaint, List.copyOf(works), List.copyOf(parts));
    }

    public record Customer(Long clientId, String name, String phone, String email, Long visitCount) {
    }

    public record Vehicle(String plateNumber, String vin, String brand, String model, Integer manufactureYear,
                          Integer mileage, FuelType fuelType, BigDecimal engineVolume, Integer enginePower) {
    }

    public record WorkItem(Long faultId, String title, Specialization category, FaultPriority priority,
                           String mechanic, BigDecimal laborHours, Decision decision) {
    }

    public record PartItem(String partNumber, String partName, int quantity, BigDecimal unitPrice, String stockStatus) {
    }

    public enum Decision {
        PENDING,
        APPROVED,
        REJECTED
    }
}
