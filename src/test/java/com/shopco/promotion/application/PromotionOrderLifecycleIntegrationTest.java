package com.shopco.promotion.application;

import com.shopco.order.domain.Order;
import com.shopco.order.domain.OrderStatus;
import com.shopco.promotion.domain.Promotion;
import com.shopco.promotion.domain.PromotionRedemption;
import com.shopco.promotion.domain.PromotionRedemptionStatus;
import com.shopco.promotion.repository.PromotionRedemptionRepository;
import com.shopco.promotion.repository.PromotionRepository;
import com.shopco.user.domain.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PromotionOrderLifecycleIntegrationTest {

    private static final String PROMOTION_CODE =
            "SAVE15";

    private static final String ORDER_NUMBER =
            "SCO-PROMO-001";

    private static final BigDecimal SUBTOTAL =
            new BigDecimal("1000.00");

    private static final BigDecimal SHIPPING_FEE =
            new BigDecimal("50.00");

    private static final BigDecimal DISCOUNT_AMOUNT =
            new BigDecimal("150.00");

    @Mock
    private PromotionRepository promotionRepository;

    @Mock
    private PromotionCalculationService calculationService;

    @Mock
    private PromotionUsageService usageService;

    @Mock
    private PromotionRedemptionRepository redemptionRepository;

    @Mock
    private Promotion promotion;

    @Mock
    private User user;

    private PromotionCheckoutService
            promotionCheckoutService;

    private PromotionRedemptionLifecycleService
            promotionRedemptionLifecycleService;

    @BeforeEach
    void setUp() {

        promotionCheckoutService =
                new PromotionCheckoutService(
                        promotionRepository,
                        calculationService,
                        usageService
                );

        promotionRedemptionLifecycleService =
                new PromotionRedemptionLifecycleService(
                        redemptionRepository
                );
    }

    /*
     * =========================================================
     * PROMOTION APPLICATION
     * =========================================================
     */

    @Test
    void applyShouldNormalizePromotionCodeValidateUsageAndCalculateDiscount() {

        UUID userId =
                UUID.randomUUID();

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

        /*
         * Promotion is currently valid.
         */
        when(
                promotion.isActive()
        ).thenReturn(
                true
        );

        when(
                promotion.getMinimumOrderAmount()
        ).thenReturn(
                new BigDecimal("500.00")
        );

        when(
                calculationService
                        .calculateDiscount(
                                promotion,
                                SUBTOTAL
                        )
        ).thenReturn(
                DISCOUNT_AMOUNT
        );

        AppliedPromotion appliedPromotion =
                promotionCheckoutService
                        .apply(
                                "  save15  ",
                                userId,
                                SUBTOTAL
                        );

        assertNotNull(
                appliedPromotion
        );

        assertSame(
                promotion,
                appliedPromotion.promotion()
        );

        assertEquals(
                0,
                DISCOUNT_AMOUNT.compareTo(
                        appliedPromotion.discountAmount()
                )
        );

        /*
         * Code must have been normalized before
         * database locking.
         */
        verify(
                promotionRepository
        ).findByCodeForUpdate(
                PROMOTION_CODE
        );

        /*
         * Usage limits must be checked before
         * checkout accepts the promotion.
         */
        verify(
                usageService
        ).validateUsageLimits(
                promotion,
                userId
        );

        verify(
                calculationService
        ).calculateDiscount(
                promotion,
                SUBTOTAL
        );
    }

    /*
     * =========================================================
     * NO PROMOTION
     * =========================================================
     */

    @Test
    void applyShouldReturnNullWhenPromotionCodeIsBlank() {

        AppliedPromotion result =
                promotionCheckoutService
                        .apply(
                                "   ",
                                UUID.randomUUID(),
                                SUBTOTAL
                        );

        assertNull(
                result
        );

        /*
         * Blank promotion codes must not touch
         * repositories or promotion logic.
         */
        verifyNoInteractions(
                promotionRepository
        );

        verifyNoInteractions(
                calculationService
        );

        verifyNoInteractions(
                usageService
        );
    }

    /*
     * =========================================================
     * ORDER PROMOTION SNAPSHOT
     * =========================================================
     */

    @Test
    void orderShouldStorePromotionDiscountAndCalculateServerSideTotal() {

        Order order =
                promotionalOrder();

        assertEquals(
                OrderStatus.PENDING_PAYMENT,
                order.getStatus()
        );

        assertEquals(
                PROMOTION_CODE,
                order.getPromotionCode()
        );

        assertEquals(
                0,
                DISCOUNT_AMOUNT.compareTo(
                        order.getDiscountAmount()
                )
        );

        /*
         * total =
         * subtotal - discount + shipping
         *
         * total =
         * 1000.00 - 150.00 + 50.00
         *
         * total =
         * 900.00
         */
        assertEquals(
                0,
                new BigDecimal("900.00")
                        .compareTo(
                                order.getTotalAmount()
                        )
        );

        assertEquals(
                "ZAR",
                order.getCurrency()
        );
    }

    /*
     * =========================================================
     * REDEMPTION CREATION
     *
     * New promotion redemption must begin in
     * RESERVED state.
     * =========================================================
     */

    @Test
    void promotionRedemptionShouldStartReservedAndSnapshotPromotionTerms() {

        Order order =
                promotionalOrder();

        stubPromotionSnapshot();

        PromotionRedemption redemption =
                new PromotionRedemption(
                        promotion,
                        order,
                        user,
                        DISCOUNT_AMOUNT
                );

        assertEquals(
                PromotionRedemptionStatus.RESERVED,
                redemption.getStatus()
        );

        assertEquals(
                PROMOTION_CODE,
                redemption.getPromotionCode()
        );

        assertEquals(
                0,
                new BigDecimal("15.00")
                        .compareTo(
                                redemption.getDiscountValue()
                        )
        );

        assertEquals(
                0,
                DISCOUNT_AMOUNT
                        .compareTo(
                                redemption.getDiscountAmount()
                        )
        );

        assertNotNull(
                redemption.getReservedAt()
        );

        assertNull(
                redemption.getRedeemedAt()
        );

        assertNull(
                redemption.getReleasedAt()
        );
    }

    /*
     * =========================================================
     * PAYMENT SUCCESS
     *
     * RESERVED -> REDEEMED
     * =========================================================
     */

    @Test
    void redeemShouldMoveReservedPromotionToRedeemed() {

        UUID orderId =
                UUID.randomUUID();

        Order order =
                promotionalOrderMock(
                        orderId
                );

        PromotionRedemption redemption =
                reservedRedemption(
                        order
                );

        when(
                redemptionRepository
                        .findByOrderIdForUpdate(
                                orderId
                        )
        ).thenReturn(
                Optional.of(
                        redemption
                )
        );

        promotionRedemptionLifecycleService
                .redeem(
                        order
                );

        assertEquals(
                PromotionRedemptionStatus.REDEEMED,
                redemption.getStatus()
        );

        assertNotNull(
                redemption.getRedeemedAt()
        );

        assertNull(
                redemption.getReleasedAt()
        );

        verify(
                redemptionRepository
        ).findByOrderIdForUpdate(
                orderId
        );
    }

    /*
     * =========================================================
     * DUPLICATE PAYMENT SUCCESS
     *
     * REDEEMED -> REDEEMED
     *
     * Must be idempotent.
     * =========================================================
     */

    @Test
    void redeemShouldBeIdempotentWhenPromotionIsAlreadyRedeemed() {

        UUID orderId =
                UUID.randomUUID();

        Order order =
                promotionalOrderMock(
                        orderId
                );

        PromotionRedemption redemption =
                reservedRedemption(
                        order
                );

        redemption.redeem();

        when(
                redemptionRepository
                        .findByOrderIdForUpdate(
                                orderId
                        )
        ).thenReturn(
                Optional.of(
                        redemption
                )
        );

        promotionRedemptionLifecycleService
                .redeem(
                        order
                );

        assertEquals(
                PromotionRedemptionStatus.REDEEMED,
                redemption.getStatus()
        );

        assertNotNull(
                redemption.getRedeemedAt()
        );
    }

    /*
     * =========================================================
     * PAYMENT FAILURE / CANCELLATION
     *
     * RESERVED -> RELEASED
     * =========================================================
     */

    @Test
    void releaseShouldMoveReservedPromotionToReleased() {

        UUID orderId =
                UUID.randomUUID();

        Order order =
                promotionalOrderMock(
                        orderId
                );

        PromotionRedemption redemption =
                reservedRedemption(
                        order
                );

        when(
                redemptionRepository
                        .findByOrderIdForUpdate(
                                orderId
                        )
        ).thenReturn(
                Optional.of(
                        redemption
                )
        );

        promotionRedemptionLifecycleService
                .release(
                        order
                );

        assertEquals(
                PromotionRedemptionStatus.RELEASED,
                redemption.getStatus()
        );

        assertNotNull(
                redemption.getReleasedAt()
        );

        assertNull(
                redemption.getRedeemedAt()
        );
    }

    /*
     * =========================================================
     * DUPLICATE FAILURE / CANCELLATION
     *
     * RELEASED -> RELEASED
     *
     * Must be idempotent.
     * =========================================================
     */

    @Test
    void releaseShouldBeIdempotentWhenPromotionIsAlreadyReleased() {

        UUID orderId =
                UUID.randomUUID();

        Order order =
                promotionalOrderMock(
                        orderId
                );

        PromotionRedemption redemption =
                reservedRedemption(
                        order
                );

        redemption.release();

        when(
                redemptionRepository
                        .findByOrderIdForUpdate(
                                orderId
                        )
        ).thenReturn(
                Optional.of(
                        redemption
                )
        );

        promotionRedemptionLifecycleService
                .release(
                        order
                );

        assertEquals(
                PromotionRedemptionStatus.RELEASED,
                redemption.getStatus()
        );

        assertNotNull(
                redemption.getReleasedAt()
        );
    }

    /*
     * =========================================================
     * REDEEMED PROMOTION CANNOT BE RELEASED
     *
     * Once payment succeeds, the coupon has been
     * consumed and may not be restored.
     * =========================================================
     */

    @Test
    void releaseShouldRejectAlreadyRedeemedPromotion() {

        UUID orderId =
                UUID.randomUUID();

        Order order =
                promotionalOrderMock(
                        orderId
                );

        PromotionRedemption redemption =
                reservedRedemption(
                        order
                );

        redemption.redeem();

        when(
                redemptionRepository
                        .findByOrderIdForUpdate(
                                orderId
                        )
        ).thenReturn(
                Optional.of(
                        redemption
                )
        );

        assertThrows(
                IllegalStateException.class,
                () ->
                        promotionRedemptionLifecycleService
                                .release(
                                        order
                                )
        );

        assertEquals(
                PromotionRedemptionStatus.REDEEMED,
                redemption.getStatus()
        );

        assertNotNull(
                redemption.getRedeemedAt()
        );

        assertNull(
                redemption.getReleasedAt()
        );
    }

    /*
     * =========================================================
     * RELEASED PROMOTION CANNOT LATER BE REDEEMED
     *
     * A failed/cancelled purchase may not later
     * consume the released reservation.
     * =========================================================
     */

    @Test
    void redeemShouldRejectReleasedPromotion() {

        UUID orderId =
                UUID.randomUUID();

        Order order =
                promotionalOrderMock(
                        orderId
                );

        PromotionRedemption redemption =
                reservedRedemption(
                        order
                );

        redemption.release();

        when(
                redemptionRepository
                        .findByOrderIdForUpdate(
                                orderId
                        )
        ).thenReturn(
                Optional.of(
                        redemption
                )
        );

        assertThrows(
                IllegalStateException.class,
                () ->
                        promotionRedemptionLifecycleService
                                .redeem(
                                        order
                                )
        );

        assertEquals(
                PromotionRedemptionStatus.RELEASED,
                redemption.getStatus()
        );
    }

    /*
     * =========================================================
     * NON-PROMOTIONAL ORDER
     *
     * No redemption record should exist or be queried.
     * =========================================================
     */

    @Test
    void lifecycleShouldIgnoreOrderWithoutPromotion() {

        Order order =
                org.mockito.Mockito.mock(
                        Order.class
                );

        when(
                order.getPromotionCode()
        ).thenReturn(
                null
        );

        promotionRedemptionLifecycleService
                .redeem(
                        order
                );

        promotionRedemptionLifecycleService
                .release(
                        order
                );

        verifyNoInteractions(
                redemptionRepository
        );
    }

    /*
     * =========================================================
     * PROMOTIONAL ORDER WITHOUT REDEMPTION
     *
     * This represents inconsistent commerce state.
     * =========================================================
     */

    @Test
    void redeemShouldFailWhenPromotionalOrderHasNoRedemptionRecord() {

        UUID orderId =
                UUID.randomUUID();

        Order order =
                promotionalOrderMock(
                        orderId
                );

        when(
                redemptionRepository
                        .findByOrderIdForUpdate(
                                orderId
                        )
        ).thenReturn(
                Optional.empty()
        );

        assertThrows(
                IllegalStateException.class,
                () ->
                        promotionRedemptionLifecycleService
                                .redeem(
                                        order
                                )
        );
    }

    /*
     * =========================================================
     * HELPERS
     * =========================================================
     */

    private Order promotionalOrder() {

        return new Order(
                user,
                ORDER_NUMBER,
                SUBTOTAL,
                SHIPPING_FEE,
                PROMOTION_CODE,
                DISCOUNT_AMOUNT,
                "ZAR",
                "Archibold",
                "Kganyago",
                "0712345678",
                "10 Main Street",
                null,
                "Pretoria",
                "Gauteng",
                "0002",
                "ZA",
                "checkout-promo-001"
        );
    }

    private Order promotionalOrderMock(
            UUID orderId
    ) {

        Order order =
                org.mockito.Mockito.mock(
                        Order.class
                );

        when(
                order.getId()
        ).thenReturn(
                orderId
        );

        when(
                order.getPromotionCode()
        ).thenReturn(
                PROMOTION_CODE
        );

        return order;
    }

    private PromotionRedemption reservedRedemption(
            Order order
    ) {

        stubPromotionSnapshot();

        return new PromotionRedemption(
                promotion,
                order,
                user,
                DISCOUNT_AMOUNT
        );
    }

    private void stubPromotionSnapshot() {

        when(
                promotion.getCode()
        ).thenReturn(
                PROMOTION_CODE
        );

        when(
                promotion.getDiscountValue()
        ).thenReturn(
                new BigDecimal("15.00")
        );
    }
}