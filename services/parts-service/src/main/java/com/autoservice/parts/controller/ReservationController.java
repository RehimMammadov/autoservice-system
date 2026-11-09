package com.autoservice.parts.controller;

import com.autoservice.parts.dto.response.ReservationResponse;
import com.autoservice.parts.model.ReservationStatus;
import com.autoservice.parts.service.ReservationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Reservations", description = "Parts reserved for approved repairs")
@RestController
@RequestMapping("/api/parts/reservations")
@RequiredArgsConstructor
public class ReservationController {

    private final ReservationService reservationService;

    @Operation(summary = "Reservations, newest first, optionally filtered by status")
    @GetMapping
    public List<ReservationResponse> findAll(@RequestParam(required = false) ReservationStatus status) {
        return reservationService.findAll(status);
    }

    @Operation(summary = "Reservation of a visit")
    @GetMapping("/visit/{visitId}")
    public ReservationResponse findByVisit(@PathVariable Long visitId) {
        return reservationService.findByVisit(visitId);
    }
}
