package com.autoservice.parts.controller;

import com.autoservice.common.messaging.MessageHeaders;
import com.autoservice.parts.dto.request.PartRequestCreateRequest;
import com.autoservice.parts.dto.request.PartRequestOrderRequest;
import com.autoservice.parts.dto.request.PartRequestRejectRequest;
import com.autoservice.parts.dto.response.PartRequestResponse;
import com.autoservice.parts.model.PartRequestStatus;
import com.autoservice.parts.service.PartRequestService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Tag(name = "Part requests", description = "Mechanic asks the warehouse for a part: order from a supplier, receive, issue or reject")
@RestController
@RequestMapping("/api/parts/requests")
@RequiredArgsConstructor
public class PartRequestController {

    private static final String UNKNOWN_USER = "unknown";

    private final PartRequestService partRequestService;

    @Operation(summary = "Part requests, newest first, optionally by status and visit")
    @GetMapping
    public List<PartRequestResponse> findAll(@RequestParam(required = false) PartRequestStatus status,
                                             @RequestParam(required = false) Long visitId) {
        return partRequestService.findAll(status, visitId);
    }

    @Operation(summary = "Number of part requests per status")
    @GetMapping("/counts")
    public Map<PartRequestStatus, Long> counts() {
        return partRequestService.counts();
    }

    @Operation(summary = "Part request by id")
    @GetMapping("/{id}")
    public PartRequestResponse findById(@PathVariable Long id) {
        return partRequestService.findById(id);
    }

    @Operation(summary = "Mechanic requests a part for a visit: from the catalog or a new one by name")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PartRequestResponse create(@Valid @RequestBody PartRequestCreateRequest request,
                                      @RequestHeader(name = MessageHeaders.USER_NAME, defaultValue = UNKNOWN_USER)
                                      String username) {
        return partRequestService.create(request, username);
    }

    @Operation(summary = "Link an open supplier order to the request, status ORDERED")
    @PostMapping("/{id}/order")
    public PartRequestResponse order(@PathVariable Long id, @Valid @RequestBody PartRequestOrderRequest request,
                                     @RequestHeader(name = MessageHeaders.USER_NAME, defaultValue = UNKNOWN_USER)
                                     String username) {
        return partRequestService.order(id, request.supplierOrderId(), username);
    }

    @Operation(summary = "Mark an ordered request as received; delivery of the supplier order does it automatically")
    @PostMapping("/{id}/receive")
    public PartRequestResponse receive(@PathVariable Long id,
                                       @RequestHeader(name = MessageHeaders.USER_NAME, defaultValue = UNKNOWN_USER)
                                       String username) {
        return partRequestService.receive(id, username);
    }

    @Operation(summary = "Hand the part over to the mechanic: needs enough available stock")
    @PostMapping("/{id}/issue")
    public PartRequestResponse issue(@PathVariable Long id,
                                     @RequestHeader(name = MessageHeaders.USER_NAME, defaultValue = UNKNOWN_USER)
                                     String username) {
        return partRequestService.issue(id, username);
    }

    @Operation(summary = "Reject the request with a reason")
    @PostMapping("/{id}/reject")
    public PartRequestResponse reject(@PathVariable Long id, @Valid @RequestBody PartRequestRejectRequest request,
                                      @RequestHeader(name = MessageHeaders.USER_NAME, defaultValue = UNKNOWN_USER)
                                      String username) {
        return partRequestService.reject(id, request.reason(), username);
    }

    @Operation(summary = "Remove a new request before it is ordered: the mechanic who made it or the warehouse")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable Long id,
                       @RequestHeader(name = MessageHeaders.USER_NAME, defaultValue = UNKNOWN_USER) String username,
                       @RequestHeader(name = MessageHeaders.USER_ROLES, required = false) String roles) {
        Set<String> userRoles = roles == null ? Set.of()
                : Arrays.stream(roles.split(",")).map(String::trim).collect(Collectors.toSet());
        partRequestService.remove(id, username, userRoles);
    }
}
