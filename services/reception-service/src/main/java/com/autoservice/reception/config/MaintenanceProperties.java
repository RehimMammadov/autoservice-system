package com.autoservice.reception.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.ZoneId;

@ConfigurationProperties(prefix = "app.maintenance")
public record MaintenanceProperties(
        ZoneId timeZone,
        String reminderCron,
        boolean remindOnRelease,
        String companyName,
        String companyPhone,
        String companyAddress
) {
}
