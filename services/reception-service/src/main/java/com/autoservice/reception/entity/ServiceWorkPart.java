package com.autoservice.reception.entity;

import com.autoservice.common.model.PartCategory;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
public class ServiceWorkPart {

    @Enumerated(EnumType.STRING)
    @Column(name = "part_category", nullable = false, length = 30)
    private PartCategory category;

    @Column(nullable = false, length = 60)
    private String label;

    @Column(nullable = false)
    private Integer quantity;

    @Column(nullable = false)
    private boolean optional;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder;
}
