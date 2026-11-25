package com.autoservice.reception.controller;

import com.autoservice.reception.dto.request.ClientRequest;
import com.autoservice.reception.dto.response.ClientHistoryResponse;
import com.autoservice.reception.dto.response.ClientResponse;
import com.autoservice.reception.dto.response.ClientSummaryResponse;
import com.autoservice.reception.service.ClientService;
import com.autoservice.reception.service.VisitService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Clients", description = "Service center clients")
@RestController
@RequestMapping("/api/reception/clients")
@RequiredArgsConstructor
public class ClientController {

    private final ClientService clientService;
    private final VisitService visitService;

    @Operation(summary = "List all clients")
    @GetMapping
    public List<ClientResponse> findAll() {
        return clientService.findAll();
    }

    @Operation(summary = "Clients with their cars, number of visits and last visit, most recent first")
    @GetMapping("/overview")
    public List<ClientSummaryResponse> overview() {
        return clientService.overview();
    }

    @Operation(summary = "Get client by id")
    @GetMapping("/{id}")
    public ClientResponse findById(@PathVariable Long id) {
        return clientService.findById(id);
    }

    @Operation(summary = "Client with all cars and visits including ordered works and invoice status")
    @GetMapping("/{id}/history")
    public ClientHistoryResponse history(@PathVariable Long id) {
        return visitService.findClientHistory(id);
    }

    @Operation(summary = "Update client name, phone and email")
    @PutMapping("/{id}")
    public ClientResponse update(@PathVariable Long id, @Valid @RequestBody ClientRequest request) {
        return clientService.update(id, request);
    }
}
