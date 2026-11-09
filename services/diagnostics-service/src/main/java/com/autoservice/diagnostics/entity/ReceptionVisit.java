package com.autoservice.diagnostics.entity;

import com.autoservice.common.event.car.CarArrivedEvent;
import com.autoservice.common.model.FuelType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "reception_visits")
@Getter
@Setter
@NoArgsConstructor
public class ReceptionVisit {

    @Id
    @Column(name = "visit_id")
    private Long visitId;

    @Column(name = "plate_number", nullable = false, length = 12)
    private String plateNumber;

    @Column(nullable = false, length = 500)
    private String complaint;

    @Column(name = "arrived_at", nullable = false)
    private Instant arrivedAt;

    @Column(name = "client_id")
    private Long clientId;

    @Column(name = "client_name", length = 100)
    private String clientName;

    @Column(name = "client_phone", length = 20)
    private String clientPhone;

    @Column(name = "client_email", length = 100)
    private String clientEmail;

    @Column(name = "client_visit_count")
    private Long clientVisitCount;

    @Column(length = 17)
    private String vin;

    @Column(length = 50)
    private String brand;

    @Column(length = 50)
    private String model;

    @Column(name = "manufacture_year")
    private Integer manufactureYear;

    private Integer mileage;

    @Enumerated(EnumType.STRING)
    @Column(name = "fuel_type", length = 20)
    private FuelType fuelType;

    @Column(name = "engine_volume", precision = 3, scale = 1)
    private BigDecimal engineVolume;

    @Column(name = "engine_power")
    private Integer enginePower;

    @Column(name = "bay_name", length = 50)
    private String bayName;

    @Column(name = "released_at")
    private Instant releasedAt;

    public static ReceptionVisit from(CarArrivedEvent event) {
        ReceptionVisit visit = new ReceptionVisit();
        visit.visitId = event.visitId();
        visit.plateNumber = event.plateNumber();
        visit.complaint = event.complaint();
        visit.arrivedAt = event.occurredAt();
        visit.clientId = event.clientId();
        visit.clientName = event.clientName();
        visit.clientPhone = event.clientPhone();
        visit.clientEmail = event.clientEmail();
        visit.clientVisitCount = event.clientVisitCount() > 0 ? event.clientVisitCount() : null;
        visit.vin = event.vin();
        visit.brand = event.brand();
        visit.model = event.model();
        visit.manufactureYear = event.manufactureYear();
        visit.mileage = event.mileage();
        visit.fuelType = event.fuelType();
        visit.engineVolume = event.engineVolume();
        visit.enginePower = event.enginePower();
        return visit;
    }
}
