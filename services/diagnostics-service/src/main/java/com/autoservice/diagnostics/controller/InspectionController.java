package com.autoservice.diagnostics.controller;

import com.autoservice.diagnostics.dto.request.CreateInspectionRequest;
import com.autoservice.diagnostics.dto.request.FaultPartRequest;
import com.autoservice.diagnostics.dto.request.FaultRequest;
import com.autoservice.diagnostics.dto.response.FaultResponse;
import com.autoservice.diagnostics.dto.response.InspectionResponse;
import com.autoservice.diagnostics.dto.response.InspectionSummaryResponse;
import com.autoservice.diagnostics.model.InspectionStatus;
import com.autoservice.diagnostics.service.InspectionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Inspections", description = "Car inspections and faults found")
@RestController
@RequestMapping("/api/diagnostics/inspections")
@RequiredArgsConstructor
public class InspectionController {

    private final InspectionService inspectionService;

    @Operation(summary = "Start inspection; the least loaded mechanic becomes the inspector")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InspectionResponse create(@Valid @RequestBody CreateInspectionRequest request) {
        return inspectionService.create(request);
    }

    @Operation(summary = "List inspections, optionally filtered by status")
    @GetMapping
    public List<InspectionSummaryResponse> findAll(@RequestParam(required = false) InspectionStatus status) {
        return inspectionService.findAll(status);
    }

    @Operation(summary = "Get inspection with faults ordered by priority")
    @GetMapping("/{id}")
    public InspectionResponse findById(@PathVariable Long id) {
        return inspectionService.findById(id);
    }

    @Operation(summary = "Record a fault; a mechanic of the fault category with the lowest workload is assigned")
    @PostMapping("/{id}/faults")
    @ResponseStatus(HttpStatus.CREATED)
    public FaultResponse addFault(@PathVariable Long id, @Valid @RequestBody FaultRequest request) {
        return inspectionService.addFault(id, request);
    }

    @Operation(summary = "Add a part to a recorded fault while the inspection is in progress; the quantity grows for the same part")
    @PostMapping("/{id}/faults/{faultId}/parts")
    public FaultResponse addPart(@PathVariable Long id, @PathVariable Long faultId,
                                 @Valid @RequestBody FaultPartRequest request) {
        return inspectionService.addPart(id, faultId, request);
    }

    @Operation(summary = "Remove a fault while the inspection is in progress")
    @DeleteMapping("/{id}/faults/{faultId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeFault(@PathVariable Long id, @PathVariable Long faultId) {
        inspectionService.removeFault(id, faultId);
    }

    @Operation(summary = "Complete inspection")
    @PostMapping("/{id}/complete")
    public InspectionResponse complete(@PathVariable Long id) {
        return inspectionService.complete(id);
    }
}
