package com.autoservice.notification.dto;

import com.autoservice.notification.model.StaffNotificationType;

import java.time.Instant;

public record StaffNotificationResponse(
        Long id,
        StaffNotificationType type,
        String title,
        String message,
        String link,
        Long visitId,
        Instant createdAt,
        boolean unread
) {
}
