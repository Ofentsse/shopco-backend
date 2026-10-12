package com.shopco.promotion.application;

import com.shopco.promotion.domain.Promotion;
import com.shopco.promotion.repository.PromotionRepository;
import com.shopco.shared.exception.PromotionNotApplicableException;
import com.shopco.shared.exception.PromotionNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Service
public class PromotionCheckoutService {

    private final PromotionRepository promotionRepository;
    private final PromotionCalculationService calculationService;
    private final PromotionUsageService usageService;

    public PromotionCheckoutService(
            PromotionRepository promotionRepository,
            PromotionCalculationService calculationService,
            PromotionUsageService usageService
    ) {

        this.promotionRepository =
                promotionRepository;

        this.calculationService =
                calculationService;

        this.usageService =
                usageService;
    }

    @Transactional
    public AppliedPromotion apply(
            String promotionCode,
            UUID userId,
            BigDecimal subtotal
    ) {

        if (promotionCode == null
                || promotionCode.isBlank()) {

            return null;
        }

        String normalizedCode =
                promotionCode
                        .trim()
                        .toUpperCase(
                                Locale.ROOT
                        );

        /*
         * Lock this promotion while validating
         * limits and reserving its redemption.
         */
        Promotion promotion =
                promotionRepository
                        .findByCodeForUpdate(
                                normalizedCode
                        )
                        .orElseThrow(
                                () ->
                                        new PromotionNotFoundException(
                                                normalizedCode
                                        )
                        );

        validatePromotion(
                promotion,
                subtotal
        );

        usageService.validateUsageLimits(
                promotion,
                userId
        );

        BigDecimal discountAmount =
                calculationService
                        .calculateDiscount(
                                promotion,
                                subtotal
                        );

        return new AppliedPromotion(
                promotion,
                discountAmount
        );
    }

    private void validatePromotion(
            Promotion promotion,
            BigDecimal subtotal
    ) {

        Instant now =
                Instant.now();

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

        BigDecimal minimum =
                promotion.getMinimumOrderAmount();

        if (minimum != null
                && subtotal.compareTo(minimum) < 0) {

            throw new PromotionNotApplicableException(
                    "Order subtotal does not meet the minimum amount required for this promotion."
            );
        }
    }
}