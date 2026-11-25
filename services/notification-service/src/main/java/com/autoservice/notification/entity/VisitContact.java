package com.autoservice.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "visit_contacts")
@Getter
@Setter
@NoArgsConstructor
public class VisitContact {

    @Id
    @Column(name = "visit_id")
    private Long visitId;

    @Column(name = "client_id")
    private Long clientId;

    @Column(name = "client_name", length = 100)
    private String clientName;

    @Column(length = 100)
    private String email;

    @Column(length = 20)
    private String phone;

    @Column(name = "plate_number", nullable = false, length = 12)
    private String plateNumber;

    @Column(length = 110)
    private String car;

    @Column(name = "bay_name", length = 50)
    private String bayName;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public String firstName() {
        if (clientName == null || clientName.isBlank()) {
            return "client";
        }
        return clientName.trim().split("\\s+")[0];
    }

    public String vehicle() {
        return car == null || car.isBlank() ? plateNumber : car + " " + plateNumber;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }
}
