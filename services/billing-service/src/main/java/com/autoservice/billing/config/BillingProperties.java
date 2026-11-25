package com.autoservice.billing.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Validated
@ConfigurationProperties(prefix = "app.billing")
public record BillingProperties(
        @NotNull @DecimalMin("0.00") BigDecimal laborRate,
        @NotBlank String currency,
        @NotBlank String timeZone,
        @Valid @NotNull Company company,
        @Valid @NotNull Bonus bonus,
        @Valid @NotNull Prepayment prepayment
) {

    public record Company(@NotBlank String name, @NotBlank String address, @NotBlank String phone) {
    }

    public record Bonus(@NotEmpty List<@Valid Tier> tiers) {

        public Optional<Tier> tier(int points) {
            return tiers.stream().filter(tier -> tier.points() == points).findFirst();
        }
    }

    public record Tier(@Positive int points,
                       @NotNull @DecimalMin("0.01") @DecimalMax("100.00") BigDecimal percent) {
    }

    public record Prepayment(@NotNull @DecimalMin("0.00") BigDecimal partsThreshold,
                             @NotNull @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal percent) {
    }
}
