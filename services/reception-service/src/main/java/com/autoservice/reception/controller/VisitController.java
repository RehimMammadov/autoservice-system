package com.autoservice.reception.controller;

import com.autoservice.common.model.VisitStatus;
import com.autoservice.reception.dto.request.CancelVisitRequest;
import com.autoservice.reception.dto.request.CreateVisitRequest;
import com.autoservice.reception.dto.response.VisitResponse;
import com.autoservice.reception.service.VisitService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Visits", description = "Car arrivals and visits")
@RestController
@RequestMapping("/api/reception/visits")
@RequiredArgsConstructor
public class VisitController {

    private final VisitService visitService;

    @Operation(summary = "Register car arrival")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VisitResponse registerArrival(@Valid @RequestBody CreateVisitRequest request) {
        return visitService.registerArrival(request);
    }

    @Operation(summary = "Cancel visit before inspection; a freed bay goes to the next car in queue")
    @PostMapping("/{id}/cancel")
    public VisitResponse cancel(@PathVariable Long id, @Valid @RequestBody CancelVisitRequest request) {
        return visitService.cancel(id, request);
    }

    @Operation(summary = "Release car to client; the freed bay goes to the next car in queue")
    @PostMapping("/{id}/release")
    public VisitResponse release(@PathVariable Long id) {
        return visitService.release(id);
    }

    @Operation(summary = "List visits, optionally filtered by status")
    @GetMapping
    public List<VisitResponse> findAll(@RequestParam(required = false) VisitStatus status) {
        return visitService.findAll(status);
    }

    @Operation(summary = "Get visit by id")
    @GetMapping("/{id}")
    public VisitResponse findById(@PathVariable Long id) {
        return visitService.findById(id);
    }
}
