package com.autoservice.diagnostics.controller;

import com.autoservice.diagnostics.dto.response.FaultResponse;
import com.autoservice.diagnostics.dto.response.InspectionResponse;
import com.autoservice.diagnostics.service.InspectionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Visit diagnostics", description = "Diagnostics data by reception visit id")
@RestController
@RequestMapping("/api/diagnostics/visits")
@RequiredArgsConstructor
public class VisitDiagnosticsController {

    private final InspectionService inspectionService;

    @Operation(summary = "Inspection of a visit")
    @GetMapping("/{visitId}/inspection")
    public InspectionResponse findInspection(@PathVariable Long visitId) {
        return inspectionService.findByVisit(visitId);
    }

    @Operation(summary = "Faults of a visit, CRITICAL first")
    @GetMapping("/{visitId}/faults")
    public List<FaultResponse> findFaults(@PathVariable Long visitId) {
        return inspectionService.findFaultsByVisit(visitId);
    }
}
