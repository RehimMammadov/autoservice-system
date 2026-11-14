package com.autoservice.diagnostics.dto.response;

import com.autoservice.diagnostics.model.InspectionStatus;

import java.util.List;

public record VisitWorksResponse(
        Long visitId,
        Long inspectionId,
        InspectionStatus status,
        String inspectorName,
        List<FaultResponse> faults
) {
}
