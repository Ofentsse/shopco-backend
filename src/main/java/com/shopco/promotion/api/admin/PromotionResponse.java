package com.shopco.promotion.api.admin;

import com.shopco.promotion.domain.DiscountType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PromotionResponse(

        UUID id,
        String code,
        String name,
        String description,

        DiscountType discountType,
        BigDecimal discountValue,
        String currency,

        BigDecimal minimumOrderAmount,
        BigDecimal maximumDiscountAmount,

        Instant startsAt,
        Instant endsAt,

        Integer maxTotalUses,
        Integer maxUsesPerCustomer,

        boolean active,

        long version,

        Instant createdAt,
        Instant updatedAt
) {
}