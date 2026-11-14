package com.autoservice.diagnostics.controller;

import com.autoservice.diagnostics.dto.request.ApprovalRequest;
import com.autoservice.diagnostics.dto.request.RepairStatusRequest;
import com.autoservice.diagnostics.dto.response.FaultResponse;
import com.autoservice.diagnostics.dto.response.InspectionResponse;
import com.autoservice.diagnostics.dto.response.VisitWorksResponse;
import com.autoservice.diagnostics.service.InspectionService;
import com.autoservice.diagnostics.service.RepairFlowService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Visit diagnostics", description = "Diagnostics data, client approval and repair status by reception visit id")
@RestController
@RequestMapping("/api/diagnostics/visits")
@RequiredArgsConstructor
public class VisitDiagnosticsController {

    private final InspectionService inspectionService;
    private final RepairFlowService repairFlowService;

    @Operation(summary = "Inspections and faults of several visits at once, for client service history")
    @GetMapping("/works")
    public List<VisitWorksResponse> findWorks(@RequestParam List<Long> visitIds) {
        return inspectionService.findWorksByVisits(visitIds);
    }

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

    @Operation(summary = "Client decision per fault: approve or reject each one")
    @PostMapping("/{visitId}/approval")
    public InspectionResponse approve(@PathVariable Long visitId, @Valid @RequestBody ApprovalRequest request) {
        return repairFlowService.decide(visitId, request);
    }

    @Operation(summary = "Repair status: IN_REPAIR starts the repair, REPAIRED completes it")
    @PatchMapping("/{visitId}/status")
    public InspectionResponse changeStatus(@PathVariable Long visitId, @Valid @RequestBody RepairStatusRequest request) {
        return repairFlowService.changeStatus(visitId, request);
    }
}
