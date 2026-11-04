package com.autoservice.reception.controller;

import com.autoservice.reception.dto.response.CarHistoryResponse;
import com.autoservice.reception.dto.response.CarsInServiceResponse;
import com.autoservice.reception.service.VisitService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Cars", description = "Cars in service and visit history")
@RestController
@RequestMapping("/api/reception/cars")
@RequiredArgsConstructor
public class CarController {

    private final VisitService visitService;

    @Operation(summary = "Count and list of cars currently in service")
    @GetMapping("/in-service")
    public CarsInServiceResponse findCarsInService() {
        return visitService.findCarsInService();
    }

    @Operation(summary = "Visit history of a car by plate number")
    @GetMapping("/{plate}/history")
    public CarHistoryResponse findHistory(@PathVariable String plate) {
        return visitService.findCarHistory(plate);
    }
}
