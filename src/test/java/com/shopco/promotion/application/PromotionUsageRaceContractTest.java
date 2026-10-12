package com.shopco.promotion.application;

import com.shopco.promotion.domain.Promotion;
import com.shopco.promotion.domain.PromotionRedemptionStatus;
import com.shopco.promotion.repository.PromotionRedemptionRepository;
import com.shopco.promotion.repository.PromotionRepository;
import com.shopco.shared.exception.PromotionNotApplicableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PromotionUsageRaceContractTest {

    private static final String PROMOTION_CODE =
            "FLASH1";

    private static final BigDecimal SUBTOTAL =
            new BigDecimal("1000.00");

    private static final BigDecimal DISCOUNT =
            new BigDecimal("100.00");

    private static final List<PromotionRedemptionStatus>
            ACTIVE_STATUSES =
            List.of(
                    PromotionRedemptionStatus.RESERVED,
                    PromotionRedemptionStatus.REDEEMED
            );

    @Mock
    private PromotionRepository
            promotionRepository;

    @Mock
    private PromotionRedemptionRepository
            redemptionRepository;

    @Mock
    private PromotionCalculationService
            calculationService;

    @Mock
    private Promotion
            promotion;

    private PromotionUsageService
            promotionUsageService;

    private PromotionCheckoutService
            promotionCheckoutService;

    private UUID promotionId;

    private UUID customerAId;

    private UUID customerBId;

    @BeforeEach
    void setUp() {

        promotionId =
                UUID.randomUUID();

        customerAId =
                UUID.randomUUID();

        customerBId =
                UUID.randomUUID();

        promotionUsageService =
                new PromotionUsageService(
                        redemptionRepository
                );

        promotionCheckoutService =
                new PromotionCheckoutService(
                        promotionRepository,
                        calculationService,
                        promotionUsageService
                );
    }

    /*
     * =========================================================
     * CONTRACT 1
     *
     * RESERVED usage counts against the total
     * promotion usage limit.
     * =========================================================
     */

    @Test
    void reservedUsageShouldBlockPromotionWhenTotalLimitIsReached() {

        when(
                promotion.getId()
        ).thenReturn(
                promotionId
        );

        when(
                promotion.getMaxTotalUses()
        ).thenReturn(
                1
        );

        when(
                redemptionRepository
                        .countByPromotion_IdAndStatusIn(
                                promotionId,
                                ACTIVE_STATUSES
                        )
        ).thenReturn(
                1L
        );

        assertThrows(
                PromotionNotApplicableException.class,
                () ->
                        promotionUsageService
                                .validateUsageLimits(
                                        promotion,
                                        customerBId
                                )
        );

        verify(
                redemptionRepository
        ).countByPromotion_IdAndStatusIn(
                promotionId,
                ACTIVE_STATUSES
        );

        verify(
                redemptionRepository,
                never()
        ).countByPromotion_IdAndUser_IdAndStatusIn(
                eq(promotionId),
                eq(customerBId),
                eq(ACTIVE_STATUSES)
        );
    }

    /*
     * =========================================================
     * CONTRACT 2
     *
     * REDEEMED usage also counts against the
     * total promotion usage limit.
     * =========================================================
     */

    @Test
    void redeemedUsageShouldAlsoCountAgainstTotalLimit() {

        when(
                promotion.getId()
        ).thenReturn(
                promotionId
        );

        when(
                promotion.getMaxTotalUses()
        ).thenReturn(
                2
        );

        when(
                redemptionRepository
                        .countByPromotion_IdAndStatusIn(
                                promotionId,
                                ACTIVE_STATUSES
                        )
        ).thenReturn(
                2L
        );

        assertThrows(
                PromotionNotApplicableException.class,
                () ->
                        promotionUsageService
                                .validateUsageLimits(
                                        promotion,
                                        customerBId
                                )
        );

        verify(
                redemptionRepository
        ).countByPromotion_IdAndStatusIn(
                promotionId,
                ACTIVE_STATUSES
        );
    }

    /*
     * =========================================================
     * CONTRACT 3
     *
     * Per-customer usage limit is enforced.
     * =========================================================
     */

    @Test
    void activeUsageShouldBlockCustomerWhenPerCustomerLimitIsReached() {

        when(
                promotion.getId()
        ).thenReturn(
                promotionId
        );

        when(
                promotion.getMaxTotalUses()
        ).thenReturn(
                null
        );

        when(
                promotion.getMaxUsesPerCustomer()
        ).thenReturn(
                1
        );

        when(
                redemptionRepository
                        .countByPromotion_IdAndUser_IdAndStatusIn(
                                promotionId,
                                customerAId,
                                ACTIVE_STATUSES
                        )
        ).thenReturn(
                1L
        );

        assertThrows(
                PromotionNotApplicableException.class,
                () ->
                        promotionUsageService
                                .validateUsageLimits(
                                        promotion,
                                        customerAId
                                )
        );

        verify(
                redemptionRepository
        ).countByPromotion_IdAndUser_IdAndStatusIn(
                promotionId,
                customerAId,
                ACTIVE_STATUSES
        );

        verify(
                redemptionRepository,
                never()
        ).countByPromotion_IdAndStatusIn(
                eq(promotionId),
                eq(ACTIVE_STATUSES)
        );
    }

    /*
     * =========================================================
     * CONTRACT 4
     *
     * RELEASED redemptions do not consume
     * promotion capacity.
     *
     * PromotionUsageService queries only:
     *
     * RESERVED
     * REDEEMED
     * =========================================================
     */

    @Test
    void releasedUsageShouldNotConsumePromotionCapacity() {

        when(
                promotion.getId()
        ).thenReturn(
                promotionId
        );

        when(
                promotion.getMaxTotalUses()
        ).thenReturn(
                1
        );

        when(
                promotion.getMaxUsesPerCustomer()
        ).thenReturn(
                1
        );

        when(
                redemptionRepository
                        .countByPromotion_IdAndStatusIn(
                                promotionId,
                                ACTIVE_STATUSES
                        )
        ).thenReturn(
                0L
        );

        when(
                redemptionRepository
                        .countByPromotion_IdAndUser_IdAndStatusIn(
                                promotionId,
                                customerAId,
                                ACTIVE_STATUSES
                        )
        ).thenReturn(
                0L
        );

        promotionUsageService
                .validateUsageLimits(
                        promotion,
                        customerAId
                );

        verify(
                redemptionRepository
        ).countByPromotion_IdAndStatusIn(
                promotionId,
                ACTIVE_STATUSES
        );

        verify(
                redemptionRepository
        ).countByPromotion_IdAndUser_IdAndStatusIn(
                promotionId,
                customerAId,
                ACTIVE_STATUSES
        );
    }

    /*
     * =========================================================
     * CONTRACT 5
     *
     * SERIALIZED PROMOTION RACE
     *
     * maxTotalUses = 1
     *
     * Customer A:
     *
     * active uses = 0
     * allowed
     *
     * Customer A commits RESERVED redemption.
     *
     * Customer B:
     *
     * active uses = 1
     * rejected
     * =========================================================
     */

    @Test
    void secondSerializedCheckoutShouldLoseWhenFirstReservationConsumesLastUse() {

        when(
                promotionRepository
                        .findByCodeForUpdate(
                                PROMOTION_CODE
                        )
        ).thenReturn(
                Optional.of(
                        promotion
                )
        );

        when(
                promotion.isActive()
        ).thenReturn(
                true
        );

        when(
                promotion.getMaxTotalUses()
        ).thenReturn(
                1
        );

        /*
         * IMPORTANT:
         *
         * This scenario tests the GLOBAL
         * promotion limit only.
         *
         * There is no customer-specific limit.
         */
        when(
                promotion.getMaxUsesPerCustomer()
        ).thenReturn(
                null
        );

        when(
                promotion.getId()
        ).thenReturn(
                promotionId
        );

        /*
         * First checkout sees:
         *
         * active usage = 0
         *
         * Second checkout sees:
         *
         * active usage = 1
         */
        when(
                redemptionRepository
                        .countByPromotion_IdAndStatusIn(
                                promotionId,
                                ACTIVE_STATUSES
                        )
        ).thenReturn(
                0L,
                1L
        );

        when(
                calculationService
                        .calculateDiscount(
                                promotion,
                                SUBTOTAL
                        )
        ).thenReturn(
                DISCOUNT
        );

        /*
         * =========================================================
         * CUSTOMER A WINS
         * =========================================================
         */

        AppliedPromotion first =
                promotionCheckoutService
                        .apply(
                                " flash1 ",
                                customerAId,
                                SUBTOTAL
                        );

        assertNotNull(
                first
        );

        assertEquals(
                promotion,
                first.promotion()
        );

        assertEquals(
                0,
                DISCOUNT.compareTo(
                        first.discountAmount()
                )
        );

        /*
         * =========================================================
         * CUSTOMER B CONTINUES AFTER A COMMITS
         * =========================================================
         */

        assertThrows(
                PromotionNotApplicableException.class,
                () ->
                        promotionCheckoutService
                                .apply(
                                        "FLASH1",
                                        customerBId,
                                        SUBTOTAL
                                )
        );

        verify(
                promotionRepository,
                times(2)
        ).findByCodeForUpdate(
                PROMOTION_CODE
        );

        verify(
                redemptionRepository,
                times(2)
        ).countByPromotion_IdAndStatusIn(
                promotionId,
                ACTIVE_STATUSES
        );

        /*
         * Discount calculated only for the
         * winning customer.
         */
        verify(
                calculationService,
                times(1)
        ).calculateDiscount(
                promotion,
                SUBTOTAL
        );
    }

    /*
     * =========================================================
     * CONTRACT 6
     *
     * Promotion checkout operation order:
     *
     * 1. lock promotion
     * 2. validate usage
     * 3. calculate discount
     * =========================================================
     */

    @Test
    void promotionCheckoutShouldLockBeforeUsageValidationAndDiscountCalculation() {

        PromotionUsageService usageService =
                org.mockito.Mockito.mock(
                        PromotionUsageService.class
                );

        PromotionCheckoutService service =
                new PromotionCheckoutService(
                        promotionRepository,
                        calculationService,
                        usageService
                );

        when(
                promotionRepository
                        .findByCodeForUpdate(
                                PROMOTION_CODE
                        )
        ).thenReturn(
                Optional.of(
                        promotion
                )
        );

        when(
                promotion.isActive()
        ).thenReturn(
                true
        );

        when(
                calculationService
                        .calculateDiscount(
                                promotion,
                                SUBTOTAL
                        )
        ).thenReturn(
                DISCOUNT
        );

        AppliedPromotion result =
                service.apply(
                        " flash1 ",
                        customerAId,
                        SUBTOTAL
                );

        assertNotNull(
                result
        );

        InOrder order =
                inOrder(
                        promotionRepository,
                        usageService,
                        calculationService
                );

        order.verify(
                promotionRepository
        ).findByCodeForUpdate(
                PROMOTION_CODE
        );

        order.verify(
                usageService
        ).validateUsageLimits(
                promotion,
                customerAId
        );

        order.verify(
                calculationService
        ).calculateDiscount(
                promotion,
                SUBTOTAL
        );
    }
}