package com.autoservice.billing.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(info = @Info(
        title = "Billing Service API",
        version = "1.0",
        description = "Cost estimates after diagnosis, final invoices after repair and payments"
))
public class OpenApiConfig {
}
