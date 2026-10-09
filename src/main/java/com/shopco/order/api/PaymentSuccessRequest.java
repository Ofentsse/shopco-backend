package com.shopco.order.api;

import com.shopco.shared.validation.ValidationLimits;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record PaymentSuccessRequest(

        @NotBlank
        @Size(
                max =
                        ValidationLimits
                                .PAYMENT_PROVIDER_MAX
        )
        String provider,

        @NotBlank
        @Size(
                max =
                        ValidationLimits
                                .PAYMENT_EVENT_ID_MAX
        )
        String eventId,

        @NotNull
        @DecimalMin("0.00")
        @Digits(
                integer = 10,
                fraction = 2
        )
        BigDecimal amount,

        @NotBlank
        @Pattern(
                regexp = "^[A-Z]{3}$",
                message =
                        "Currency must be a three-letter uppercase code."
        )
        String currency

) {
}