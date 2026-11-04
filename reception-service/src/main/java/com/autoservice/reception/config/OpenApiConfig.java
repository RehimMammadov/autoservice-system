package com.autoservice.reception.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(info = @Info(
        title = "Reception Service API",
        version = "1.0",
        description = "Clients, cars and visits of the car service center"
))
public class OpenApiConfig {
}
