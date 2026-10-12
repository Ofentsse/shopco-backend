package com.shopco.promotion.repository;

import com.shopco.promotion.domain.PromotionRedemption;
import com.shopco.promotion.domain.PromotionRedemptionStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface PromotionRedemptionRepository
        extends JpaRepository<PromotionRedemption, UUID> {

    Optional<PromotionRedemption> findByOrder_Id(
            UUID orderId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select r
            from PromotionRedemption r
            where r.order.id = :orderId
            """)
    Optional<PromotionRedemption> findByOrderIdForUpdate(
            @Param("orderId")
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