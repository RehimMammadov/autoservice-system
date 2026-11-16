package com.autoservice.diagnostics.entity;

import com.autoservice.common.model.VisitType;
import com.autoservice.diagnostics.model.InspectionStatus;
import com.autoservice.diagnostics.model.ApprovalStatus;
import com.autoservice.diagnostics.model.PartsStatus;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Entity
@Table(name = "inspections")
@Getter
@Setter
@NoArgsConstructor
public class Inspection {

    private static final Comparator<Fault> BY_PRIORITY =
            Comparator.comparing(Fault::getPriority).thenComparing(Fault::getId, Comparator.nullsLast(Long::compare));

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "visit_id", nullable = false, unique = true, updatable = false)
    private Long visitId;

    @Column(name = "plate_number", nullable = false, length = 12)
    private String plateNumber;

    @Column(nullable = false, length = 500)
    private String complaint;

    @Column(name = "client_complaint", nullable = false)
    private boolean clientComplaint = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "visit_type", nullable = false, length = 10)
    private VisitType visitType = VisitType.REPAIR;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InspectionStatus status;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inspector_id", nullable = false)
    private Mechanic inspector;

    @OneToMany(mappedBy = "inspection", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Fault> faults = new ArrayList<>();

    @Column(name = "started_at", nullable = false, updatable = false)
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "estimate_sent_at")
    private Instant estimateSentAt;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "parts_status", length = 20)
    private PartsStatus partsStatus;

    @Column(name = "repair_started_at")
    private Instant repairStartedAt;

    @Column(name = "estimated_completion_at")
    private Instant estimatedCompletionAt;

    @Column(name = "repair_completed_at")
    private Instant repairCompletedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public void addFault(Fault fault) {
        fault.setInspection(this);
        faults.add(fault);
    }

    public List<Fault> getFaultsByPriority() {
        return faults.stream().sorted(BY_PRIORITY).toList();
    }

    public int getFaultCount() {
        return faults.size();
    }

    public BigDecimal getTotalLaborHours() {
        return faults.stream().map(Fault::getLaborHours).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public List<Fault> getApprovedFaults() {
        return faults.stream().filter(Fault::isApproved).sorted(BY_PRIORITY).toList();
    }

    public List<Fault> getRejectedFaults() {
        return faults.stream().filter(Fault::isRejected).sorted(BY_PRIORITY).toList();
    }

    public boolean hasPendingFaults() {
        return faults.stream().anyMatch(fault -> fault.getApproval() == ApprovalStatus.PENDING);
    }

    public BigDecimal getApprovedLaborHours() {
        return faults.stream().filter(Fault::isApproved).map(Fault::getLaborHours).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        startedAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}
