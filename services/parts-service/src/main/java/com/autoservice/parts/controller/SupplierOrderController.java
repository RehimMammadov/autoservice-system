package com.autoservice.parts.controller;

import com.autoservice.parts.dto.request.NewPartOrderRequest;
import com.autoservice.parts.dto.request.SupplierOrderCreateRequest;
import com.autoservice.parts.dto.response.SupplierOrderResponse;
import com.autoservice.parts.model.SupplierOrderStatus;
import com.autoservice.parts.service.SupplierOrderService;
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

@Tag(name = "Supplier orders", description = "Automatic and manual orders to suppliers, delivery to stock")
@RestController
@RequestMapping("/api/parts/supplier-orders")
@RequiredArgsConstructor
public class SupplierOrderController {

    private final SupplierOrderService supplierOrderService;

    @Operation(summary = "Supplier orders, newest first, optionally filtered by status")
    @GetMapping
    public List<SupplierOrderResponse> findAll(@RequestParam(required = false) SupplierOrderStatus status) {
        return supplierOrderService.findAll(status);
    }

    @Operation(summary = "Supplier order by id")
    @GetMapping("/{id}")
    public SupplierOrderResponse findById(@PathVariable Long id) {
        return supplierOrderService.findById(id);
    }

    @Operation(summary = "Order a part manually, cheapest active supplier when supplierId is empty")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SupplierOrderResponse create(@Valid @RequestBody SupplierOrderCreateRequest request) {
        return supplierOrderService.placeManual(request);
    }

    @Operation(summary = "Order a part that is not in the catalog yet: it is added with zero stock and ordered")
    @PostMapping("/new-part")
    @ResponseStatus(HttpStatus.CREATED)
    public SupplierOrderResponse createForNewPart(@Valid @RequestBody NewPartOrderRequest request) {
        return supplierOrderService.placeForNewPart(request);
    }

    @Operation(summary = "Supplier delivered the order: stock grows and waiting repairs get their parts")
    @PostMapping("/{id}/deliver")
    public SupplierOrderResponse deliver(@PathVariable Long id) {
        return supplierOrderService.deliver(id);
    }

    @Operation(summary = "Cancel an open supplier order")
    @PostMapping("/{id}/cancel")
    public SupplierOrderResponse cancel(@PathVariable Long id) {
        return supplierOrderService.cancel(id);
    }
}
