package com.autoservice.reception.pdf;

import java.util.List;

public record ServiceHistoryView(
        String generatedAt,
        Company company,
        Car car,
        Owner owner,
        List<Plan> plan,
        long dueCount,
        List<OilChange> oilChanges,
        List<VisitRow> visits,
        List<String> plates
) {

    public record Company(String name, String address, String phone) {
    }

    public record Car(String plateNumber, String vin, String model, String year, String mileage, String fuelType,
                      String engine, String oilInterval) {
    }

    public record Owner(String name, String phone, String email) {
    }

    public record Plan(String title, String status, String tone, String last, String next, String note) {
    }

    public record OilChange(int index, String date, String mileage, String oil, String filter, String interval,
                            String nextDue, Long visitId) {
    }

    public record VisitRow(Long id, String date, String type, String plate, String mileage, String status,
                           String released, String reason, List<String> works) {
    }
}
