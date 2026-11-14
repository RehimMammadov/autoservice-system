package com.autoservice.notification.dto;

import java.time.Instant;
import java.util.List;

public record StaffInboxResponse(
        long unread,
        Instant lastReadAt,
        List<StaffNotificationResponse> items
) {
}
