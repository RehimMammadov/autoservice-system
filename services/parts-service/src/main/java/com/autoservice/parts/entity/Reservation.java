package com.autoservice.parts.entity;

import com.autoservice.parts.model.ReservationStatus;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Entity
@Table(name = "reservations")
@Getter
@Setter
@NoArgsConstructor
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "visit_id", nullable = false, unique = true, updatable = false)
    private Long visitId;

    @Column(name = "inspection_id")
    private Long inspectionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReservationStatus status;

    @ElementCollection
    @CollectionTable(name = "reservation_lines", joinColumns = @JoinColumn(name = "reservation_id"))
    private List<ReservationLine> lines = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public List<ReservationLine> getReservedLines() {
        return lines.stream().filter(ReservationLine::isReserved).toList();
    }

    public List<ReservationLine> getMissingLines() {
        return lines.stream().filter(line -> !line.isReserved()).toList();
    }

    public Optional<ReservationLine> findLine(String partNumber) {
        return lines.stream().filter(line -> line.getPartNumber().equals(partNumber)).findFirst();
    }

    public void refreshStatus() {
        if (lines.isEmpty()) {
            status = ReservationStatus.RELEASED;
        } else {
            status = getMissingLines().isEmpty() ? ReservationStatus.RESERVED : ReservationStatus.WAITING_PARTS;
        }
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}
