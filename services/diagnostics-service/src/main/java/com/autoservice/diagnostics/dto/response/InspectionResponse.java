package com.autoservice.diagnostics.dto.response;

import com.autoservice.common.model.VisitType;
import com.autoservice.diagnostics.model.InspectionStatus;
import com.autoservice.diagnostics.model.PartsStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record InspectionResponse(
        Long id,
        Long visitId,
        String plateNumber,
        String complaint,
        boolean clientComplaint,
        VisitType visitType,
        InspectionStatus status,
        Long inspectorId,
        String inspectorName,
        Instant startedAt,
        Instant completedAt,
        int faultCount,
        BigDecimal totalLaborHours,
        BigDecimal approvedLaborHours,
        Instant approvedAt,
        PartsStatus partsStatus,
        Instant repairStartedAt,
        Instant estimatedCompletionAt,
        Instant repairCompletedAt,
        List<FaultResponse> faults
) {
}
