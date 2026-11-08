package com.autoservice.diagnostics.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "reception_visits")
@Getter
@NoArgsConstructor
@AllArgsConstructor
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
}
