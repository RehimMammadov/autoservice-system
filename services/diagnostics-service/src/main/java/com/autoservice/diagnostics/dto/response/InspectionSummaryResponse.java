package com.autoservice.diagnostics.dto.response;

import com.autoservice.common.model.VisitType;
import com.autoservice.diagnostics.model.InspectionStatus;

import java.time.Instant;

public record InspectionSummaryResponse(
        Long id,
        Long visitId,
        String plateNumber,
        VisitType visitType,
        boolean clientComplaint,
        InspectionStatus status,
        String inspectorName,
        Instant startedAt,
        Instant completedAt
) {
}
