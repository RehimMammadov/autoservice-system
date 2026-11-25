package com.autoservice.diagnostics.dto.response;

import com.autoservice.common.model.FaultPriority;
import com.autoservice.common.model.PartCategory;
import com.autoservice.common.model.PartGroup;
import com.autoservice.common.model.Specialization;
import com.autoservice.diagnostics.model.ApprovalStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record FaultResponse(
        Long id,
        String title,
        String description,
        Specialization category,
        PartGroup partGroup,
        String partGroupLabel,
        PartCategory partCategory,
        String partCategoryLabel,
        FaultPriority priority,
        BigDecimal laborHours,
        ApprovalStatus approval,
        Instant decidedAt,
        Long warrantyVisitId,
        boolean ordered,
        String workCode,
        Long mechanicId,
        String mechanicName,
        List<FaultPartResponse> parts
) {
}
