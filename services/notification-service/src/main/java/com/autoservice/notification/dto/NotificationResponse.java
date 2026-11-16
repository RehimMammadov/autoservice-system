package com.autoservice.notification.dto;

import com.autoservice.notification.entity.Notification;
import com.autoservice.notification.model.Channel;
import com.autoservice.notification.model.NotificationStatus;
import com.autoservice.notification.model.NotificationType;

import java.time.Instant;

public record NotificationResponse(
        Long id,
        NotificationType type,
        String eventType,
        Long visitId,
        Long clientId,
        String plateNumber,
        Channel channel,
        String recipient,
        String subject,
        String body,
        NotificationStatus status,
        int attempts,
        String lastError,
        Instant createdAt,
        Instant sentAt
) {

    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(notification.getId(), notification.getType(), notification.getEventType(),
                notification.getVisitId(), notification.getClientId(), notification.getPlateNumber(),
                notification.getChannel(), notification.getRecipient(), notification.getSubject(),
                notification.getBody(), notification.getStatus(), notification.getAttempts(),
                notification.getLastError(), notification.getCreatedAt(), notification.getSentAt());
    }
}
