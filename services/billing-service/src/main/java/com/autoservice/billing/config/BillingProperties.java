package com.autoservice.billing.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;

@Validated
@ConfigurationProperties(prefix = "app.billing")
public record BillingProperties(
        @NotNull @DecimalMin("0.00") BigDecimal laborRate,
        @NotBlank String currency,
        @NotBlank String timeZone,
        @Valid @NotNull Company company,
        @Valid @NotNull Loyalty loyalty,
        @Valid @NotNull Prepayment prepayment
) {

    public record Company(@NotBlank String name, @NotBlank String address, @NotBlank String phone) {
    }

    public record Loyalty(@PositiveOrZero int minPreviousVisits,
                          @NotNull @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal discountPercent) {
    }

    public record Prepayment(@NotNull @DecimalMin("0.00") BigDecimal partsThreshold,
                             @NotNull @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal percent) {
    }
}
