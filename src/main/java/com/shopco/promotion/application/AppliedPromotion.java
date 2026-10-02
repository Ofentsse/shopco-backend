package com.shopco.promotion.application;

import com.shopco.promotion.domain.Promotion;

import java.math.BigDecimal;

public record AppliedPromotion(

        Promotion promotion,
        BigDecimal discountAmount

) {

    public String code() {
        return promotion.getCode();
    }
}