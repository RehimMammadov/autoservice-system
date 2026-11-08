package com.autoservice.diagnostics.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class FaultPart {

    @Column(name = "part_number", nullable = false, length = 30)
    private String partNumber;

    @Column(name = "part_name", nullable = false, length = 100)
    private String partName;

    @Column(nullable = false)
    private Integer quantity;
}
