package com.autoservice.reception.controller;

import com.autoservice.reception.dto.response.ServiceWorkResponse;
import com.autoservice.reception.service.ServiceWorkService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Service works", description = "Catalog of routine works a client can order without a complaint")
@RestController
@RequestMapping("/api/reception/service-works")
@RequiredArgsConstructor
public class ServiceWorkController {

    private final ServiceWorkService serviceWorkService;

    @Operation(summary = "Active service works with the part categories the client chooses products for")
    @GetMapping
    public List<ServiceWorkResponse> catalog() {
        return serviceWorkService.catalog();
    }
}
