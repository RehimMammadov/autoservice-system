package com.autoservice.reception.entity;

import com.autoservice.common.model.PartCategory;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class VisitWorkPart {

    @Enumerated(EnumType.STRING)
    @Column(name = "part_category", nullable = false, length = 30)
    private PartCategory category;

    @Column(name = "part_number", nullable = false, length = 30)
    private String partNumber;

    @Column(name = "part_name", nullable = false, length = 100)
    private String partName;

    @Column(nullable = false)
    private Integer quantity;
}
