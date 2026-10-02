package com.shopco.promotion.repository;

import com.shopco.promotion.domain.PromotionRedemption;
import com.shopco.promotion.domain.PromotionRedemptionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface PromotionRedemptionRepository
        extends JpaRepository<PromotionRedemption, UUID> {

    Optional<PromotionRedemption>
    findByOrder_Id(
            UUID orderId
    );

    long countByPromotion_IdAndStatusIn(
            UUID promotionId,
            Collection<PromotionRedemptionStatus> statuses
    );

    long countByPromotion_IdAndUser_IdAndStatusIn(
            UUID promotionId,
            UUID userId,
            Collection<PromotionRedemptionStatus> statuses
    );
}