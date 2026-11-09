package com.autoservice.parts.controller;

import com.autoservice.parts.dto.request.SparePartRequest;
import com.autoservice.parts.dto.request.StockChangeRequest;
import com.autoservice.parts.dto.response.SparePartResponse;
import com.autoservice.parts.service.SparePartService;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Spare parts", description = "Warehouse catalog with prices and stock")
@RestController
@RequestMapping("/api/parts")
@RequiredArgsConstructor
public class SparePartController {

    private final SparePartService sparePartService;

    @Operation(summary = "All spare parts with stock, reserved and available quantity")
    @GetMapping
    public List<SparePartResponse> findAll() {
        return sparePartService.findAll();
    }

    @Operation(summary = "Spare part by id")
    @GetMapping("/{id}")
    public SparePartResponse findById(@PathVariable Long id) {
        return sparePartService.findById(id);
    }

    @Operation(summary = "Spare part by part number")
    @GetMapping("/number/{partNumber}")
    public SparePartResponse findByPartNumber(@PathVariable String partNumber) {
        return sparePartService.findByPartNumber(partNumber);
    }

    @Operation(summary = "Add spare part to the catalog")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SparePartResponse create(@Valid @RequestBody SparePartRequest request) {
        return sparePartService.create(request);
    }

    @Operation(summary = "Update spare part")
    @PutMapping("/{id}")
    public SparePartResponse update(@PathVariable Long id, @Valid @RequestBody SparePartRequest request) {
        return sparePartService.update(id, request);
    }

    @Operation(summary = "Change stock: positive delta is a delivery, negative is a write-off")
    @PatchMapping("/{id}/stock")
    public SparePartResponse changeStock(@PathVariable Long id, @Valid @RequestBody StockChangeRequest request) {
        return sparePartService.changeStock(id, request);
    }

    @Operation(summary = "Delete spare part that is not reserved")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        sparePartService.delete(id);
    }
}
