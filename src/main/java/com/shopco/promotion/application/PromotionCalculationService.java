package com.shopco.promotion.application;

import com.shopco.promotion.domain.DiscountType;
import com.shopco.promotion.domain.Promotion;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class PromotionCalculationService {

    private static final BigDecimal ONE_HUNDRED =
            BigDecimal.valueOf(100);

    public BigDecimal calculateDiscount(
            Promotion promotion,
            BigDecimal subtotal
    ) {

        if (subtotal == null
                || subtotal.compareTo(BigDecimal.ZERO) < 0) {

            throw new IllegalArgumentException(
                    "Subtotal must not be negative."
            );
        }

        BigDecimal discount;

        if (promotion.getDiscountType()
                == DiscountType.PERCENTAGE) {

            discount =
                    subtotal
                            .multiply(
                                    promotion.getDiscountValue()
                            )
                            .divide(
                                    ONE_HUNDRED,
                                    2,
                                    RoundingMode.HALF_UP
                            );

        } else {

            discount =
                    promotion.getDiscountValue()
                            .setScale(
                                    2,
                                    RoundingMode.HALF_UP
                            );
        }

        /*
         * Apply optional maximum discount cap.
         */
        BigDecimal maximumDiscount =
                promotion.getMaximumDiscountAmount();

        if (maximumDiscount != null
                && discount.compareTo(
                        maximumDiscount
                ) > 0) {

            discount =
                    maximumDiscount;
        }

        /*
         * Discount may never exceed subtotal.
         */
        if (discount.compareTo(subtotal) > 0) {
            discount = subtotal;
        }

        return discount.setScale(
                2,
                RoundingMode.HALF_UP
        );
    }
}