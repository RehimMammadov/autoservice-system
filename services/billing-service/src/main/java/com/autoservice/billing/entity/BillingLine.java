package com.autoservice.billing.entity;

import com.autoservice.billing.model.LineType;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Embeddable
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class BillingLine {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private LineType type;

    @Column(nullable = false, length = 30)
    private String reference;

    @Column(nullable = false, length = 150)
    private String description;

    @Column(length = 150)
    private String details;

    @Column(nullable = false, precision = 7, scale = 2)
    private BigDecimal quantity;

    @Column(name = "unit_price", precision = 10, scale = 2)
    private BigDecimal unitPrice;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private boolean charged;

    @Column(nullable = false)
    private boolean warranty;

    @Column(length = 100)
    private String note;
}
