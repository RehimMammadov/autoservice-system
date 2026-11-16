package com.autoservice.notification.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(info = @Info(
        title = "Notification Service API",
        version = "1.0",
        description = "Emails and SMS sent to clients about their visits, built from Kafka events"
))
public class OpenApiConfig {
}
