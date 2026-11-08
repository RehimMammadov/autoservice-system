package com.autoservice.reception.controller;

import com.autoservice.reception.dto.request.BayRequest;
import com.autoservice.reception.dto.request.BayStatusRequest;
import com.autoservice.reception.dto.response.BayResponse;
import com.autoservice.reception.model.BayStatus;
import com.autoservice.reception.service.ServiceBayService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Service bays", description = "Service bays and automatic car assignment")
@RestController
@RequestMapping("/api/reception/bays")
@RequiredArgsConstructor
public class ServiceBayController {

    private final ServiceBayService bayService;

    @Operation(summary = "List bays, optionally filtered by status")
    @GetMapping
    public List<BayResponse> findAll(@RequestParam(required = false) BayStatus status) {
        return bayService.findAll(status);
    }

    @Operation(summary = "Get bay by id")
    @GetMapping("/{id}")
    public BayResponse findById(@PathVariable Long id) {
        return bayService.findById(id);
    }

    @Operation(summary = "Create bay; the oldest waiting car is assigned to it automatically")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BayResponse create(@Valid @RequestBody BayRequest request) {
        return bayService.create(request);
    }

    @Operation(summary = "Rename bay")
    @PutMapping("/{id}")
    public BayResponse rename(@PathVariable Long id, @Valid @RequestBody BayRequest request) {
        return bayService.rename(id, request);
    }

    @Operation(summary = "Change bay status: FREE or OUT_OF_SERVICE")
    @PatchMapping("/{id}/status")
    public BayResponse changeStatus(@PathVariable Long id, @Valid @RequestBody BayStatusRequest request) {
        return bayService.changeStatus(id, request);
    }

    @Operation(summary = "Delete bay without visit history")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        bayService.delete(id);
    }
}
