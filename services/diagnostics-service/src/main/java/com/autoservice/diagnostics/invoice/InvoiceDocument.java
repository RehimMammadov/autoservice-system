package com.autoservice.diagnostics.invoice;

import java.util.List;

public record InvoiceDocument(
        String title,
        String number,
        String issuedAt,
        Company company,
        Visit visit,
        Client client,
        Car car,
        List<WorkLine> works,
        List<PartRow> parts,
        Totals totals,
        List<String> notes
) {

    public record Company(String name, String address, String phone) {
    }

    public record Visit(Long id, String status, String bay, String arrivedAt, String releasedAt, String complaint,
                        String inspector, String estimatedCompletion) {
    }

    public record Client(String name, String phone, String email, String visitCount) {
    }

    public record Car(String plateNumber, String vin, String brandModel, String year, String mileage,
                      String fuelType, String engineVolume, String enginePower) {
    }

    public record WorkLine(int index, String title, String category, String priority, String mechanic,
                           String hours, String rate, String amount, String decision, boolean charged) {
    }

    public record PartRow(int index, String partNumber, String name, int quantity, String unitPrice,
                          String amount, String status) {
    }

    public record Totals(String laborHours, String labor, String parts, String total, String currency) {
    }
}
