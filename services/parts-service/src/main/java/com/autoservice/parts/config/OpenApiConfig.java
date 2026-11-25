package com.autoservice.parts.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(info = @Info(
        title = "Parts Service API",
        version = "1.0",
        description = "Spare parts warehouse: stock, prices and reservations for repairs"
))
public class OpenApiConfig {
}
