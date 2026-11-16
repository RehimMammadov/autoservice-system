package com.autoservice.diagnostics.entity;

import com.autoservice.common.event.car.CarArrivedEvent;
import com.autoservice.common.model.Specialization;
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
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "planned_works")
@Getter
@Setter
@NoArgsConstructor
public class PlannedWork {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 30)
    private String code;

    @Column(nullable = false, length = 150)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Specialization category;

    @Column(name = "labor_hours", nullable = false, precision = 5, scale = 2)
    private BigDecimal laborHours;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "planned_work_parts", joinColumns = @JoinColumn(name = "planned_work_id"))
    private List<FaultPart> parts = new ArrayList<>();

    public static PlannedWork from(CarArrivedEvent.OrderedWork work) {
        PlannedWork planned = new PlannedWork();
        planned.code = work.code();
        planned.title = work.title();
        planned.category = work.category();
        planned.laborHours = work.laborHours();
        if (work.parts() != null) {
            work.parts().forEach(part -> planned.parts.add(
                    new FaultPart(part.partNumber(), part.partName(), part.quantity())));
        }
        return planned;
    }
}
