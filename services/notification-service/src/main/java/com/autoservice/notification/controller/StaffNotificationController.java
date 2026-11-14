package com.autoservice.notification.controller;

import com.autoservice.common.messaging.MessageHeaders;
import com.autoservice.notification.dto.StaffInboxResponse;
import com.autoservice.notification.service.StaffNotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Staff notifications", description = "In-app notifications for employees by role: deliveries, parts, repairs, payments")
@RestController
@RequestMapping("/api/notifications/staff")
@RequiredArgsConstructor
public class StaffNotificationController {

    private static final String ANONYMOUS = "anonymous";

    private final StaffNotificationService staffNotificationService;

    @Operation(summary = "Latest notifications for the roles of the current user and the unread count")
    @GetMapping
    public StaffInboxResponse inbox(
            @RequestHeader(name = MessageHeaders.USER_NAME, defaultValue = ANONYMOUS) String username,
            @RequestHeader(name = MessageHeaders.USER_ROLES, required = false) String roles) {
        return staffNotificationService.inbox(username, roles);
    }

    @Operation(summary = "Mark all notifications of the current user as read")
    @PostMapping("/read")
    public StaffInboxResponse markRead(
            @RequestHeader(name = MessageHeaders.USER_NAME, defaultValue = ANONYMOUS) String username,
            @RequestHeader(name = MessageHeaders.USER_ROLES, required = false) String roles) {
        return staffNotificationService.markRead(username, roles);
    }
}
