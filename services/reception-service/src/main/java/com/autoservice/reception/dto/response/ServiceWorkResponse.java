package com.autoservice.reception.dto.response;

import com.autoservice.common.model.PartCategory;
import com.autoservice.common.model.Specialization;

import java.math.BigDecimal;
import java.util.List;

public record ServiceWorkResponse(
        String code,
        String title,
        String description,
        Specialization category,
        BigDecimal laborHours,
        List<Slot> parts
) {

    public record Slot(PartCategory category, String label, Integer quantity, boolean optional) {
    }
}
