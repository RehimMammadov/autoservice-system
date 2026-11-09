package com.autoservice.billing.config;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;

@Validated
@ConfigurationProperties(prefix = "app.billing")
public record BillingProperties(
        @NotNull @DecimalMin("0.00") BigDecimal laborRate,
        @NotBlank String currency
) {
}
