package com.shopco.promotion.application;

import com.shopco.promotion.domain.Promotion;
import com.shopco.promotion.domain.PromotionRedemptionStatus;
import com.shopco.promotion.repository.PromotionRedemptionRepository;
import com.shopco.shared.exception.PromotionNotApplicableException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class PromotionUsageService {

    private static final List<PromotionRedemptionStatus>
            ACTIVE_USAGE_STATUSES =
            List.of(
                    PromotionRedemptionStatus.RESERVED,
                    PromotionRedemptionStatus.REDEEMED
            );

    private final PromotionRedemptionRepository
            redemptionRepository;

    public PromotionUsageService(
            PromotionRedemptionRepository redemptionRepository
    ) {
        this.redemptionRepository =
                redemptionRepository;
    }

    @Transactional(readOnly = true)
    public void validateUsageLimits(
            Promotion promotion,
            UUID userId
    ) {

        validateTotalUsage(
                promotion
        );

        validateCustomerUsage(
                promotion,
                userId
        );
    }

    private void validateTotalUsage(
            Promotion promotion
    ) {

        Integer limit =
                promotion.getMaxTotalUses();

        if (limit == null) {
            return;
        }

        long currentUsage =
                redemptionRepository
                        .countByPromotion_IdAndStatusIn(
                                promotion.getId(),
                                ACTIVE_USAGE_STATUSES
                        );

        if (currentUsage >= limit) {

            throw new PromotionNotApplicableException(
                    "Promotion usage limit has been reached."
            );
        }
    }

    private void validateCustomerUsage(
            Promotion promotion,
            UUID userId
    ) {

        Integer limit =
                promotion.getMaxUsesPerCustomer();

        if (limit == null) {
            return;
        }

        long customerUsage =
                redemptionRepository
                        .countByPromotion_IdAndUser_IdAndStatusIn(
                                promotion.getId(),
                                userId,
                                ACTIVE_USAGE_STATUSES
                        );

        if (customerUsage >= limit) {

            throw new PromotionNotApplicableException(
                    "You have already reached the usage limit for this promotion."
            );
        }
    }
}