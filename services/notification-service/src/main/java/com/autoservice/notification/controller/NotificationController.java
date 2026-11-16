package com.autoservice.notification.controller;

import com.autoservice.notification.dto.NotificationResponse;
import com.autoservice.notification.model.NotificationStatus;
import com.autoservice.notification.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Notifications", description = "Emails and SMS sent to clients about their visits")
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @Operation(summary = "Notifications, newest first, optionally by visit, client and status")
    @GetMapping
    public List<NotificationResponse> findAll(@RequestParam(required = false) Long visitId,
                                              @RequestParam(required = false) Long clientId,
                                              @RequestParam(required = false) NotificationStatus status) {
        return notificationService.findAll(visitId, clientId, status);
    }

    @Operation(summary = "Notification by id with the full text")
    @GetMapping("/{id}")
    public NotificationResponse findById(@PathVariable Long id) {
        return notificationService.findById(id);
    }

    @Operation(summary = "Send a FAILED notification again")
    @PostMapping("/{id}/retry")
    public NotificationResponse retry(@PathVariable Long id) {
        return notificationService.retry(id);
    }
}
