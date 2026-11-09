package com.autoservice.parts.entity;

import com.autoservice.common.event.parts.PricedPartLine;
import com.autoservice.parts.model.LineStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ReservationLine {

    @Column(name = "part_number", nullable = false, length = 30)
    private String partNumber;

    @Column(name = "part_name", nullable = false, length = 100)
    private String partName;

    @Column(nullable = false)
    private Integer quantity;

    @Column(name = "unit_price", precision = 10, scale = 2)
    private BigDecimal unitPrice;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LineStatus status;

    public boolean isReserved() {
        return status == LineStatus.RESERVED;
    }

    public PricedPartLine toPricedLine() {
        return new PricedPartLine(partNumber, partName, quantity, unitPrice);
    }
}
