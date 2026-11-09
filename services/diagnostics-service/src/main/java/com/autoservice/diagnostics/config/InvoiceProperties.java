package com.autoservice.diagnostics.config;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;

@Validated
@ConfigurationProperties(prefix = "app.invoice")
public record InvoiceProperties(
        @NotBlank String companyName,
        @NotBlank String companyAddress,
        @NotBlank String companyPhone,
        @NotBlank String currency,
        @NotNull @DecimalMin("0.00") BigDecimal laborRate,
        String timeZone
) {

    public String zone() {
        return timeZone == null || timeZone.isBlank() ? "Asia/Baku" : timeZone;
    }
}
