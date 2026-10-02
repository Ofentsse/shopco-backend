package com.shopco.promotion.api.admin;

import com.shopco.promotion.domain.DiscountType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;

public record CreatePromotionRequest(

        @NotBlank
        @Size(max = 64)
        String code,

        @NotBlank
        @Size(max = 120)
        String name,

        @Size(max = 500)
        String description,

        @NotNull
        DiscountType discountType,

        @NotNull
        @DecimalMin(value = "0.01")
        @DecimalMax(value = "9999999999.99")
        BigDecimal discountValue,

        @DecimalMin(value = "0.00")
        BigDecimal minimumOrderAmount,

        @DecimalMin(value = "0.00")
        BigDecimal maximumDiscountAmount,

        Instant startsAt,

        Instant endsAt,

        @Positive
        Integer maxTotalUses,

        @Positive
        Integer maxUsesPerCustomer,

        boolean active
) {
}