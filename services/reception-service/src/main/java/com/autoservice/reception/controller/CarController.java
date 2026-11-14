package com.autoservice.reception.controller;

import com.autoservice.reception.dto.response.CarHistoryResponse;
import com.autoservice.reception.dto.response.CarResponse;
import com.autoservice.reception.dto.response.CarSummaryResponse;
import com.autoservice.reception.dto.response.CarsInServiceResponse;
import com.autoservice.reception.service.CarService;
import com.autoservice.reception.service.VisitService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Cars", description = "Cars in service, plate search and visit history")
@RestController
@RequestMapping("/api/reception/cars")
@RequiredArgsConstructor
public class CarController {

    private final VisitService visitService;
    private final CarService carService;

    @Operation(summary = "Search cars by part of the plate number, up to 10 results")
    @GetMapping
    public List<CarResponse> search(@RequestParam @Size(max = 12) String plate) {
        return carService.searchByPlate(plate);
    }

    @Operation(summary = "All cars that visited the service with owner, visit count and last visit, newest visit first")
    @GetMapping("/overview")
    public List<CarSummaryResponse> overview() {
        return carService.overview();
    }

    @Operation(summary = "Count and list of cars currently in service")
    @GetMapping("/in-service")
    public CarsInServiceResponse findCarsInService() {
        return visitService.findCarsInService();
    }

    @Operation(summary = "Car by VIN, used at reception to detect a plate change")
    @GetMapping("/vin/{vin}")
    public CarResponse findByVin(@PathVariable String vin) {
        return carService.findByVin(vin);
    }

    @Operation(summary = "Visit history and plate history of a car by plate number or VIN")
    @GetMapping("/{plate}/history")
    public CarHistoryResponse findHistory(@PathVariable String plate) {
        return visitService.findCarHistory(plate);
    }
}
