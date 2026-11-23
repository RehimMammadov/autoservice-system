package com.autoservice.billing.entity;

import com.autoservice.billing.model.DocumentKind;
import com.autoservice.billing.model.DocumentStatus;
import com.autoservice.common.model.FuelType;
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
import jakarta.persistence.OrderColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "billing_documents")
@Getter
@Setter
@NoArgsConstructor
public class BillingDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private DocumentKind kind;

    @Column(nullable = false, unique = true, length = 30, updatable = false)
    private String number;

    @Column(name = "visit_id", nullable = false, updatable = false)
    private Long visitId;

    @Column(name = "inspection_id")
    private Long inspectionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DocumentStatus status;

    @Column(name = "client_id")
    private Long clientId;

    @Column(name = "client_name", length = 100)
    private String clientName;

    @Column(name = "client_phone", length = 20)
    private String clientPhone;

    @Column(name = "client_email", length = 100)
    private String clientEmail;

    @Column(name = "client_visits")
    private Long clientVisits;

    @Column(name = "plate_number", nullable = false, length = 12)
    private String plateNumber;

    @Column(length = 17)
    private String vin;

    @Column(length = 101)
    private String car;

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

    @Column(length = 500)
    private String complaint;

    @Column(name = "bay_name", length = 50)
    private String bayName;

    @Column(name = "arrived_at")
    private Instant arrivedAt;

    @Column(length = 100)
    private String inspector;

    @Column(name = "ready_by")
    private Instant readyBy;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @Column(name = "discount_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal discountPercent = BigDecimal.ZERO;

    @Column(name = "discount_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Column(name = "bonus_points_spent", nullable = false)
    private int bonusPointsSpent;

    @Column(name = "bonus_points_earned")
    private Integer bonusPointsEarned;

    @Column(name = "warranty_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal warrantyAmount = BigDecimal.ZERO;

    @Column(name = "prepayment_required", nullable = false, precision = 12, scale = 2)
    private BigDecimal prepaymentRequired = BigDecimal.ZERO;

    @Column(name = "prepaid_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal prepaidAmount = BigDecimal.ZERO;

    @Column(name = "refund_due", nullable = false, precision = 12, scale = 2)
    private BigDecimal refundDue = BigDecimal.ZERO;

    @Column(name = "labor_rate", nullable = false, precision = 10, scale = 2)
    private BigDecimal laborRate;

    @Column(name = "labor_hours", nullable = false, precision = 7, scale = 2)
    private BigDecimal laborHours;

    @Column(name = "labor_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal laborTotal;

    @Column(name = "parts_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal partsTotal;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total;

    @Column(name = "paid_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal paidAmount = BigDecimal.ZERO;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "issued_at", nullable = false)
    private Instant issuedAt;

    @Column(name = "paid_at")
    private Instant paidAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @ElementCollection
    @CollectionTable(name = "billing_lines", joinColumns = @JoinColumn(name = "document_id"))
    @OrderColumn(name = "line_no")
    private List<BillingLine> lines = new ArrayList<>();

    public BigDecimal getAmountDue() {
        return total.subtract(paidAmount);
    }

    public boolean hasPayments() {
        return paidAmount.signum() > 0;
    }

    @PrePersist
    @PreUpdate
    void touch() {
        updatedAt = Instant.now();
    }
}
