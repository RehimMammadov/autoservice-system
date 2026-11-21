package com.autoservice.reception.entity;

import com.autoservice.reception.model.MaintenanceItem;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.time.Instant;

@Entity
@Table(name = "car_maintenance_records")
@IdClass(CarMaintenanceRecord.Key.class)
@Getter
@Setter
@NoArgsConstructor
public class CarMaintenanceRecord {

    @Id
    @Column(name = "car_id")
    private Long carId;

    @Id
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private MaintenanceItem item;

    @Column(nullable = false)
    private Integer mileage;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    public CarMaintenanceRecord(Long carId, MaintenanceItem item) {
        this.carId = carId;
        this.item = item;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @EqualsAndHashCode
    public static class Key implements Serializable {

        private Long carId;
        private MaintenanceItem item;
    }
}
