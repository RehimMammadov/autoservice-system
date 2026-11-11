package com.autoservice.reception.entity;

import com.autoservice.common.model.Specialization;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "service_works")
@Getter
@Setter
@NoArgsConstructor
public class ServiceWork {

    @Id
    @Column(length = 30)
    private String code;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(length = 300)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Specialization category;

    @Column(name = "labor_hours", nullable = false, precision = 5, scale = 2)
    private BigDecimal laborHours;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder;

    @Column(nullable = false)
    private boolean active = true;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "service_work_parts", joinColumns = @JoinColumn(name = "work_code"))
    @OrderBy("sortOrder")
    private List<ServiceWorkPart> parts = new ArrayList<>();
}
