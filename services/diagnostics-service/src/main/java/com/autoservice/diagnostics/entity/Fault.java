package com.autoservice.diagnostics.entity;

import com.autoservice.common.model.FaultPriority;
import com.autoservice.common.model.PartCategory;
import com.autoservice.common.model.PartGroup;
import com.autoservice.common.model.Specialization;
import com.autoservice.diagnostics.model.ApprovalStatus;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "faults")
@Getter
@Setter
@NoArgsConstructor
public class Fault {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inspection_id", nullable = false)
    private Inspection inspection;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(length = 1000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Specialization category;

    @Enumerated(EnumType.STRING)
    @Column(name = "part_group", length = 40)
    private PartGroup partGroup;

    @Enumerated(EnumType.STRING)
    @Column(name = "part_category", length = 40)
    private PartCategory partCategory;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private FaultPriority priority;

    @Column(name = "labor_hours", nullable = false, precision = 5, scale = 2)
    private BigDecimal laborHours;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status", nullable = false, length = 20)
    private ApprovalStatus approval = ApprovalStatus.PENDING;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Column(name = "warranty_visit_id")
    private Long warrantyVisitId;

    @Column(nullable = false)
    private boolean ordered;

    @Column(name = "work_code", length = 30)
    private String workCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mechanic_id", nullable = false)
    private Mechanic mechanic;

    @ElementCollection
    @CollectionTable(name = "fault_parts", joinColumns = @JoinColumn(name = "fault_id"))
    private List<FaultPart> parts = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public void decide(boolean approved, Instant at) {
        approval = approved ? ApprovalStatus.APPROVED : ApprovalStatus.REJECTED;
        decidedAt = at;
    }

    public boolean isApproved() {
        return approval == ApprovalStatus.APPROVED;
    }

    public boolean isRejected() {
        return approval == ApprovalStatus.REJECTED;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }
}
