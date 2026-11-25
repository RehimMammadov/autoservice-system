package com.autoservice.notification.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.time.ZoneId;

@ConfigurationProperties(prefix = "app.notification")
public record NotificationProperties(
        String from,
        String companyName,
        String companyPhone,
        String companyAddress,
        ZoneId timeZone,
        int maxAttempts,
        Duration dispatchInterval,
        int batchSize
) {
}
