package com.autoservice.reception.dto.response;

import com.autoservice.common.model.PartCategory;
import com.autoservice.common.model.Specialization;

import java.math.BigDecimal;
import java.util.List;

public record VisitWorkResponse(
        String code,
        String title,
        Specialization category,
        BigDecimal laborHours,
        List<Part> parts
) {

    public record Part(PartCategory category, String partNumber, String partName, Integer quantity) {
    }
}
