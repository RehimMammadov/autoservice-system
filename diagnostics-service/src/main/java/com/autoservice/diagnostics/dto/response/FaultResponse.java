package com.autoservice.diagnostics.dto.response;

import com.autoservice.common.model.FaultPriority;
import com.autoservice.common.model.Specialization;

import java.math.BigDecimal;
import java.util.List;

public record FaultResponse(
        Long id,
        String title,
        String description,
        Specialization category,
        FaultPriority priority,
        BigDecimal laborHours,
        Long mechanicId,
        String mechanicName,
        List<FaultPartResponse> parts
) {
}
