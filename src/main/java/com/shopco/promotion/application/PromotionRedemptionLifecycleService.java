package com.shopco.promotion.application;

import com.shopco.order.domain.Order;
import com.shopco.promotion.domain.PromotionRedemption;
import com.shopco.promotion.domain.PromotionRedemptionStatus;
import com.shopco.promotion.repository.PromotionRedemptionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PromotionRedemptionLifecycleService {

    private final PromotionRedemptionRepository
            redemptionRepository;

    public PromotionRedemptionLifecycleService(
            PromotionRedemptionRepository redemptionRepository
    ) {
        this.redemptionRepository =
                redemptionRepository;
    }

    /*
     * Called only after payment has been
     * authoritatively confirmed as successful.
     */
    @Transactional
    public void redeem(
            Order order
    ) {

        if (order == null) {
            throw new IllegalArgumentException(
                    "Order is required."
            );
        }

        /*
         * Orders without a promotion do not have
         * a redemption record.
         */
        if (order.getPromotionCode() == null) {
            return;
        }

        PromotionRedemption redemption =
                redemptionRepository
                        .findByOrderIdForUpdate(
                                order.getId()
                        )
                        .orElseThrow(
                                () ->
                                        new IllegalStateException(
                                                "Promotion redemption was not found for promotional order "
                                                        + order.getOrderNumber()
                                                        + "."
                                        )
                        );

        /*
         * Duplicate success notifications
         * are safe.
         */
        if (redemption.getStatus()
                == PromotionRedemptionStatus.REDEEMED) {

            return;
        }

        if (redemption.getStatus()
                != PromotionRedemptionStatus.RESERVED) {

            throw new IllegalStateException(
                    "Only a reserved promotion redemption can be redeemed."
            );
        }

        redemption.redeem();
    }

    /*
     * Called when the order permanently loses
     * its purchase intent:
     *
     * payment failure
     * or
     * customer/order cancellation.
     */
    @Transactional
    public void release(
            Order order
    ) {

        if (order == null) {
            throw new IllegalArgumentException(
                    "Order is required."
            );
        }

        if (order.getPromotionCode() == null) {
            return;
        }

        PromotionRedemption redemption =
                redemptionRepository
                        .findByOrderIdForUpdate(
                                order.getId()
                        )
                        .orElseThrow(
                                () ->
                                        new IllegalStateException(
                                                "Promotion redemption was not found for promotional order "
                                                        + order.getOrderNumber()
                                                        + "."
                                        )
                        );

        /*
         * Duplicate release events
         * are safe.
         */
        if (redemption.getStatus()
                == PromotionRedemptionStatus.RELEASED) {

            return;
        }

        /*
         * Never release a coupon that was
         * already consumed by a successful payment.
         */
        if (redemption.getStatus()
                == PromotionRedemptionStatus.REDEEMED) {

            throw new IllegalStateException(
                    "A redeemed promotion cannot be released."
            );
        }

        redemption.release();
    }
}