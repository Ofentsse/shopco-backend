package com.shopco.promotion.api.admin;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;

public record UpdatePromotionRequest(

        @NotBlank
        @Size(max = 120)
        String name,

        @Size(max = 500)
        String description,

        @DecimalMin(value = "0.00")
        BigDecimal minimumOrderAmount,

        @DecimalMin(value = "0.00")
        BigDecimal maximumDiscountAmount,

        Instant startsAt,

        Instant endsAt,

        @Positive
        Integer maxTotalUses,

        @Positive
        Integer maxUsesPerCustomer
) {
}