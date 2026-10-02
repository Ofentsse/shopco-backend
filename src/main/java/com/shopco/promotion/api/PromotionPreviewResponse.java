package com.shopco.promotion.api;

import com.shopco.promotion.domain.DiscountType;

import java.math.BigDecimal;

public record PromotionPreviewResponse(

        String code,
        String name,

        DiscountType discountType,
        BigDecimal discountValue,

        BigDecimal subtotal,
        BigDecimal discountAmount,
        BigDecimal totalAfterDiscount,

        String currency
) {
}