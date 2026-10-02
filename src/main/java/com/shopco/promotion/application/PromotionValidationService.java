package com.shopco.promotion.application;

import com.shopco.promotion.api.PromotionPreviewResponse;
import com.shopco.promotion.domain.Promotion;
import com.shopco.promotion.repository.PromotionRepository;
import com.shopco.shared.exception.PromotionNotApplicableException;
import com.shopco.shared.exception.PromotionNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Locale;

@Service
public class PromotionValidationService {

    private final PromotionRepository promotionRepository;
    private final PromotionCalculationService calculationService;

    public PromotionValidationService(
            PromotionRepository promotionRepository,
            PromotionCalculationService calculationService
    ) {
        this.promotionRepository =
                promotionRepository;

        this.calculationService =
                calculationService;
    }

    @Transactional(readOnly = true)
    public PromotionPreviewResponse validate(
            String promotionCode,
            BigDecimal subtotal
    ) {

        if (promotionCode == null
                || promotionCode.isBlank()) {

            throw new PromotionNotApplicableException(
                    "Promotion code must not be blank."
            );
        }

        if (subtotal == null
                || subtotal.compareTo(
                        BigDecimal.ZERO
                ) < 0) {

            throw new PromotionNotApplicableException(
                    "Order subtotal is invalid."
            );
        }

        String normalizedCode =
                promotionCode
                        .trim()
                        .toUpperCase(
                                Locale.ROOT
                        );

        Promotion promotion =
                promotionRepository
                        .findByCodeIgnoreCase(
                                normalizedCode
                        )
                        .orElseThrow(
                                () ->
                                        new PromotionNotFoundException(
                                                normalizedCode
                                        )
                        );

        Instant now =
                Instant.now();

        validateActiveState(
                promotion,
                now
        );

        validateMinimumOrderAmount(
                promotion,
                subtotal
        );

        BigDecimal normalizedSubtotal =
                subtotal.setScale(
                        2,
                        RoundingMode.HALF_UP
                );

        BigDecimal discountAmount =
                calculationService
                        .calculateDiscount(
                                promotion,
                                normalizedSubtotal
                        );

        BigDecimal totalAfterDiscount =
                normalizedSubtotal
                        .subtract(
                                discountAmount
                        )
                        .max(
                                BigDecimal.ZERO
                        )
                        .setScale(
                                2,
                                RoundingMode.HALF_UP
                        );

        return new PromotionPreviewResponse(
                promotion.getCode(),
                promotion.getName(),
                promotion.getDiscountType(),
                promotion.getDiscountValue(),
                normalizedSubtotal,
                discountAmount,
                totalAfterDiscount,
                promotion.getCurrency()
        );
    }

    private void validateActiveState(
            Promotion promotion,
            Instant now
    ) {

        if (!promotion.isActive()) {

            throw new PromotionNotApplicableException(
                    "Promotion is inactive."
            );
        }

        if (promotion.getStartsAt() != null
                && now.isBefore(
                        promotion.getStartsAt()
                )) {

            throw new PromotionNotApplicableException(
                    "Promotion has not started yet."
            );
        }

        if (promotion.getEndsAt() != null
                && !now.isBefore(
                        promotion.getEndsAt()
                )) {

            throw new PromotionNotApplicableException(
                    "Promotion has expired."
            );
        }
    }

    private void validateMinimumOrderAmount(
            Promotion promotion,
            BigDecimal subtotal
    ) {

        BigDecimal minimum =
                promotion.getMinimumOrderAmount();

        if (minimum == null) {
            return;
        }

        if (subtotal.compareTo(minimum) < 0) {

            throw new PromotionNotApplicableException(
                    "Order subtotal does not meet the minimum amount required for this promotion."
            );
        }
    }
}