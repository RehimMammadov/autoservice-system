package com.autoservice.billing.pdf;

import java.util.List;

public record PdfView(
        String title,
        String number,
        String issuedAt,
        String status,
        boolean paid,
        Company company,
        Client client,
        Car car,
        Visit visit,
        List<Line> works,
        List<Line> parts,
        List<Total> totals,
        Total grandTotal,
        List<Total> payment,
        List<String> notes
) {

    public record Company(String name, String address, String phone) {
    }

    public record Client(String name, String phone, String email, String visits) {
    }

    public record Car(String plateNumber, String vin, String model, String year, String mileage, String fuelType,
                      String engineVolume, String enginePower) {
    }

    public record Visit(Long id, String bay, String arrivedAt, String inspector, String readyBy, String complaint) {
    }

    public record Line(int index, String reference, String description, String details, String quantity,
                       String unitPrice, String amount, String note, boolean charged, boolean warranty) {
    }

    public record Total(String label, String value, boolean highlight) {
    }
}
