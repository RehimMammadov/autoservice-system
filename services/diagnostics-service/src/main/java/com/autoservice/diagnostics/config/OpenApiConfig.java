package com.autoservice.diagnostics.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(info = @Info(
        title = "Diagnostics Service API",
        version = "1.0",
        description = "Inspections, faults with priorities and mechanics of the car service center"
))
public class OpenApiConfig {
}
