package com.autoservice.diagnostics.controller;

import com.autoservice.common.model.Specialization;
import com.autoservice.diagnostics.dto.request.MechanicActiveRequest;
import com.autoservice.diagnostics.dto.request.MechanicRequest;
import com.autoservice.diagnostics.dto.response.MechanicResponse;
import com.autoservice.diagnostics.service.MechanicService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Mechanics", description = "Mechanics by specialization and current workload")
@RestController
@RequestMapping("/api/diagnostics/mechanics")
@RequiredArgsConstructor
public class MechanicController {

    private final MechanicService mechanicService;

    @Operation(summary = "List mechanics with workload, optionally filtered by specialization")
    @GetMapping
    public List<MechanicResponse> findAll(@RequestParam(required = false) Specialization specialization) {
        return mechanicService.findAll(specialization);
    }

    @Operation(summary = "Get mechanic by id")
    @GetMapping("/{id}")
    public MechanicResponse findById(@PathVariable Long id) {
        return mechanicService.findById(id);
    }

    @Operation(summary = "Hire mechanic")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MechanicResponse create(@Valid @RequestBody MechanicRequest request) {
        return mechanicService.create(request);
    }

    @Operation(summary = "Activate or deactivate mechanic")
    @PatchMapping("/{id}/active")
    public MechanicResponse changeActive(@PathVariable Long id, @Valid @RequestBody MechanicActiveRequest request) {
        return mechanicService.changeActive(id, request);
    }
}
