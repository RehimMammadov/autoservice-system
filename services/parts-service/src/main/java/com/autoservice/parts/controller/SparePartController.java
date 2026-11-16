package com.autoservice.parts.controller;

import com.autoservice.common.model.PartCategory;
import com.autoservice.common.model.PartGroup;
import com.autoservice.parts.dto.request.SparePartRequest;
import com.autoservice.parts.dto.request.StockChangeRequest;
import com.autoservice.parts.dto.request.SupplierOfferRequest;
import com.autoservice.parts.dto.response.PartGroupResponse;
import com.autoservice.parts.dto.response.SparePartResponse;
import com.autoservice.parts.dto.response.SupplierOfferResponse;
import com.autoservice.parts.service.SparePartService;
import com.autoservice.parts.service.SupplierService;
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

@Tag(name = "Spare parts", description = "Warehouse catalog with prices, stock, minimum levels, analogs and supplier offers")
@RestController
@RequestMapping("/api/parts")
@RequiredArgsConstructor
public class SparePartController {

    private final SparePartService sparePartService;
    private final SupplierService supplierService;

    @Operation(summary = "Spare parts with stock, reserved and available quantity, optionally by group, category and brand")
    @GetMapping
    public List<SparePartResponse> findAll(@RequestParam(required = false) PartGroup group,
                                           @RequestParam(required = false) PartCategory category,
                                           @RequestParam(required = false) String brand) {
        return sparePartService.findAll(group, category, brand);
    }

    @Operation(summary = "Part categories grouped: Engine Parts, Filters, Brakes and so on with their subcategories")
    @GetMapping("/categories")
    public List<PartGroupResponse> categories() {
        return PartGroupResponse.all();
    }

    @Operation(summary = "Parts whose available quantity is below the minimum stock level")
    @GetMapping("/low-stock")
    public List<SparePartResponse> findLowStock() {
        return sparePartService.findLowStock();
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

    @Operation(summary = "Analogs of a part, most available first")
    @GetMapping("/{id}/analogs")
    public List<SparePartResponse> findAnalogs(@PathVariable Long id) {
        return sparePartService.findAnalogs(id);
    }

    @Operation(summary = "Mark two parts as analogs of each other")
    @PostMapping("/{id}/analogs/{analogId}")
    public List<SparePartResponse> addAnalog(@PathVariable Long id, @PathVariable Long analogId) {
        return sparePartService.addAnalog(id, analogId);
    }

    @Operation(summary = "Remove analog link in both directions")
    @DeleteMapping("/{id}/analogs/{analogId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeAnalog(@PathVariable Long id, @PathVariable Long analogId) {
        sparePartService.removeAnalog(id, analogId);
    }

    @Operation(summary = "Supplier offers for a part, cheapest first")
    @GetMapping("/{id}/suppliers")
    public List<SupplierOfferResponse> findOffers(@PathVariable Long id) {
        return supplierService.findOffers(id);
    }

    @Operation(summary = "Add or update supplier offer for a part")
    @PutMapping("/{id}/suppliers")
    public SupplierOfferResponse saveOffer(@PathVariable Long id, @Valid @RequestBody SupplierOfferRequest request) {
        return supplierService.saveOffer(id, request);
    }

    @Operation(summary = "Remove supplier offer for a part")
    @DeleteMapping("/{id}/suppliers/{supplierId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteOffer(@PathVariable Long id, @PathVariable Long supplierId) {
        supplierService.deleteOffer(id, supplierId);
    }
}
