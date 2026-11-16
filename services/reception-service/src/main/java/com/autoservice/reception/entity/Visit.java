package com.autoservice.reception.entity;

import com.autoservice.common.model.VisitStatus;
import com.autoservice.common.model.VisitType;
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
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Entity
@Table(name = "visits")
@Getter
@Setter
@NoArgsConstructor
public class Visit {

    public static final String INVOICE_PAID = "PAID";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "car_id", nullable = false)
    private Car car;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private Client client;

    @Enumerated(EnumType.STRING)
    @Column(name = "visit_type", nullable = false, length = 10)
    private VisitType visitType = VisitType.REPAIR;

    @Column(length = 500)
    private String complaint;

    @BatchSize(size = 50)
    @OneToMany(mappedBy = "visit", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<VisitWork> works = new ArrayList<>();

    @Column(name = "plate_number", nullable = false, length = 12)
    private String plateNumber;

    @Column(nullable = false)
    private Integer mileage;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private VisitStatus status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bay_id")
    private ServiceBay bay;

    @Column(name = "bay_assigned_at")
    private Instant bayAssignedAt;

    @Column(name = "cancel_reason", length = 300)
    private String cancelReason;

    @Column(name = "estimated_ready_at")
    private Instant estimatedReadyAt;

    @Column(name = "payment_required", nullable = false)
    private boolean paymentRequired;

    @Column(name = "invoice_number", length = 30)
    private String invoiceNumber;

    @Column(name = "invoice_status", length = 20)
    private String invoiceStatus;

    @Column(name = "amount_due", precision = 12, scale = 2)
    private BigDecimal amountDue;

    @Column(name = "arrived_at", nullable = false, updatable = false)
    private Instant arrivedAt;

    @Column(name = "released_at")
    private Instant releasedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public void addWork(VisitWork work) {
        work.setVisit(this);
        works.add(work);
    }

    public boolean isPaid() {
        return !paymentRequired || INVOICE_PAID.equals(invoiceStatus);
    }

    public String getReason() {
        boolean hasComplaint = complaint != null && !complaint.isBlank();
        String service = works.isEmpty() ? null
                : "Service: " + works.stream().map(VisitWork::getTitle).collect(Collectors.joining(", "));
        if (hasComplaint && service != null) {
            return service + ". Complaint: " + complaint;
        }
        return hasComplaint ? complaint : service;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        arrivedAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}
