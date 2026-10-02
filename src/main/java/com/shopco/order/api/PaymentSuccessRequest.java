package com.shopco.order.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record PaymentSuccessRequest(

        @NotBlank
        @Size(max = 50)
        String provider,

        @NotBlank
        @Size(max = 150)
        String eventId,

        @NotNull
        @DecimalMin("0.00")
        BigDecimal amount,

        @NotBlank
        @Pattern(regexp = "^[A-Z]{3}$")
        String currency

) {
}