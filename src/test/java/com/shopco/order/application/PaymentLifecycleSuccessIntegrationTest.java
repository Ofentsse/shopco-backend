package com.shopco.order.application;

import com.shopco.catalog.domain.ProductVariant;
import com.shopco.inventory.domain.Inventory;
import com.shopco.inventory.repository.InventoryRepository;
import com.shopco.order.api.PaymentSuccessRequest;
import com.shopco.order.domain.Order;
import com.shopco.order.domain.OrderItem;
import com.shopco.order.domain.OrderStatus;
import com.shopco.order.domain.PaymentEvent;
import com.shopco.order.repository.OrderRepository;
import com.shopco.order.repository.PaymentEventRepository;
import com.shopco.promotion.application.PromotionRedemptionLifecycleService;
import com.shopco.shared.exception.PaymentAmountMismatchException;
import com.shopco.shared.exception.PaymentEventConflictException;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentLifecycleSuccessIntegrationTest {

    private static final String ORDER_NUMBER =
            "SCO-PAYMENT-001";

    private static final BigDecimal ORDER_TOTAL =
            new BigDecimal("599.98");

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private PaymentEventRepository paymentEventRepository;

    @Mock
    private InventoryRepository inventoryRepository;

    @Mock
    private PromotionRedemptionLifecycleService
            promotionRedemptionLifecycleService;

    @Mock
    private PaymentSuccessRequest request;

    @Mock
    private User user;

    @Mock
    private ProductVariant variant;

    private PaymentLifecycleService
            paymentLifecycleService;

    private UUID variantId;

    @BeforeEach
    void setUp() {

        variantId =
                UUID.randomUUID();

        paymentLifecycleService =
                new PaymentLifecycleService(
                        orderRepository,
                        paymentEventRepository,
                        inventoryRepository,
                        promotionRedemptionLifecycleService
                );
    }

    /*
     * =========================================================
     * SUCCESSFUL PAYMENT
     * =========================================================
     */

    @Test
    void paymentSucceededShouldCommitInventoryMarkOrderPaidAndRecordEvent() {

        Order order =
                pendingOrder();

        OrderItem orderItem =
                org.mockito.Mockito.mock(
                        OrderItem.class
                );

        when(
                orderItem.getVariant()
        ).thenReturn(
                variant
        );

        when(
                orderItem.getQuantity()
        ).thenReturn(
                2
        );

        when(
                variant.getId()
        ).thenReturn(
                variantId
        );

        order.addItem(
                orderItem
        );

        /*
         * Checkout previously reserved 2 units.
         *
         * Before payment:
         *
         * quantity on hand = 10
         * quantity reserved = 2
         * available = 8
         */
        Inventory inventory =
                new Inventory(
                        variant,
                        10,
                        2
                );

        inventory.reserve(
                2
        );

        when(
                orderRepository
                        .findByOrderNumberForUpdate(
                                ORDER_NUMBER
                        )
        ).thenReturn(
                Optional.of(
                        order
                )
        );

        stubSuccessfulRequest(
                " PayFast ",
                " evt-success-001 ",
                ORDER_TOTAL,
                " zar "
        );

        when(
                paymentEventRepository
                        .findByProviderAndProviderEventId(
                                "payfast",
                                "evt-success-001"
                        )
        ).thenReturn(
                Optional.empty()
        );

        when(
                inventoryRepository
                        .findByVariantIdForUpdate(
                                variantId
                        )
        ).thenReturn(
                Optional.of(
                        inventory
                )
        );

        var response =
                paymentLifecycleService
                        .paymentSucceeded(
                                "  " + ORDER_NUMBER + "  ",
                                request
                        );

        assertNotNull(
                response
        );

        /*
         * ---------------------------------------------------------
         * ORDER STATE
         * ---------------------------------------------------------
         */

        assertEquals(
                OrderStatus.PAID,
                order.getStatus()
        );

        /*
         * ---------------------------------------------------------
         * INVENTORY SETTLEMENT
         * ---------------------------------------------------------
         *
         * The checkout reservation becomes
         * a completed sale.
         *
         * Before:
         *
         * on hand   = 10
         * reserved  = 2
         *
         * After:
         *
         * on hand   = 8
         * reserved  = 0
         */

        assertEquals(
                8,
                inventory.getQuantityOnHand()
        );

        assertEquals(
                0,
                inventory.getQuantityReserved()
        );

        assertEquals(
                8,
                inventory.getAvailableQuantity()
        );

        /*
         * ---------------------------------------------------------
         * PROMOTION
         * ---------------------------------------------------------
         */

        verify(
                promotionRedemptionLifecycleService
        ).redeem(
                order
        );

        /*
         * ---------------------------------------------------------
         * PAYMENT EVENT
         * ---------------------------------------------------------
         *
         * Current implementation uses
         * saveAndFlush() so that the database
         * uniqueness constraint is claimed before
         * inventory settlement continues.
         */

        verify(
                paymentEventRepository
        ).findByProviderAndProviderEventId(
                "payfast",
                "evt-success-001"
        );

        verify(
                paymentEventRepository
        ).saveAndFlush(
                any(PaymentEvent.class)
        );

        verify(
                inventoryRepository
        ).findByVariantIdForUpdate(
                variantId
        );
    }

    /*
     * =========================================================
     * AMOUNT MISMATCH
     * =========================================================
     */

    @Test
    void paymentSucceededShouldRejectIncorrectPaymentAmount() {

        Order order =
                pendingOrder();

        when(
                orderRepository
                        .findByOrderNumberForUpdate(
                                ORDER_NUMBER
                        )
        ).thenReturn(
                Optional.of(
                        order
                )
        );

        stubSuccessfulRequest(
                "payfast",
                "evt-wrong-amount",
                new BigDecimal("500.00"),
                "ZAR"
        );

        when(
                paymentEventRepository
                        .findByProviderAndProviderEventId(
                                "payfast",
                                "evt-wrong-amount"
                        )
        ).thenReturn(
                Optional.empty()
        );

        assertThrows(
                PaymentAmountMismatchException.class,
                () ->
                        paymentLifecycleService
                                .paymentSucceeded(
                                        ORDER_NUMBER,
                                        request
                                )
        );

        /*
         * Order must remain unpaid.
         */
        assertEquals(
                OrderStatus.PENDING_PAYMENT,
                order.getStatus()
        );

        /*
         * Incorrect provider amount must not
         * modify inventory.
         */
        verifyNoInteractions(
                inventoryRepository
        );

        /*
         * Promotion cannot be redeemed.
         */
        verifyNoInteractions(
                promotionRedemptionLifecycleService
        );

        /*
         * Invalid payment cannot claim an event.
         */
        verify(
                paymentEventRepository,
                never()
        ).saveAndFlush(
                any(PaymentEvent.class)
        );
    }

    /*
     * =========================================================
     * CURRENCY MISMATCH
     * =========================================================
     */

    @Test
    void paymentSucceededShouldRejectIncorrectCurrency() {

        Order order =
                pendingOrder();

        when(
                orderRepository
                        .findByOrderNumberForUpdate(
                                ORDER_NUMBER
                        )
        ).thenReturn(
                Optional.of(
                        order
                )
        );

        stubSuccessfulRequest(
                "payfast",
                "evt-wrong-currency",
                ORDER_TOTAL,
                "USD"
        );

        when(
                paymentEventRepository
                        .findByProviderAndProviderEventId(
                                "payfast",
                                "evt-wrong-currency"
                        )
        ).thenReturn(
                Optional.empty()
        );

        assertThrows(
                PaymentAmountMismatchException.class,
                () ->
                        paymentLifecycleService
                                .paymentSucceeded(
                                        ORDER_NUMBER,
                                        request
                                )
        );

        assertEquals(
                OrderStatus.PENDING_PAYMENT,
                order.getStatus()
        );

        verifyNoInteractions(
                inventoryRepository
        );

        verifyNoInteractions(
                promotionRedemptionLifecycleService
        );

        verify(
                paymentEventRepository,
                never()
        ).saveAndFlush(
                any(PaymentEvent.class)
        );
    }

    /*
     * =========================================================
     * SAME PROVIDER EVENT + SAME ORDER
     *
     * Normal provider retry.
     * =========================================================
     */

    @Test
    void paymentSucceededShouldBeIdempotentForRepeatedProviderEvent() {

        UUID orderId =
                UUID.randomUUID();

        Order order =
                org.mockito.Mockito.mock(
                        Order.class
                );

        Order eventOrder =
                org.mockito.Mockito.mock(
                        Order.class
                );

        PaymentEvent existingEvent =
                org.mockito.Mockito.mock(
                        PaymentEvent.class
                );

        when(
                orderRepository
                        .findByOrderNumberForUpdate(
                                ORDER_NUMBER
                        )
        ).thenReturn(
                Optional.of(
                        order
                )
        );

        /*
         * Current service normalizes all four
         * provider payment fields before performing
         * the provider-event lookup.
         */
        stubSuccessfulRequest(
                "PAYFAST",
                "evt-duplicate-001",
                ORDER_TOTAL,
                "ZAR"
        );

        when(
                paymentEventRepository
                        .findByProviderAndProviderEventId(
                                "payfast",
                                "evt-duplicate-001"
                        )
        ).thenReturn(
                Optional.of(
                        existingEvent
                )
        );

        when(
                existingEvent.getOrder()
        ).thenReturn(
                eventOrder
        );

        when(
                eventOrder.getId()
        ).thenReturn(
                orderId
        );

        when(
                order.getId()
        ).thenReturn(
                orderId
        );

        var response =
                paymentLifecycleService
                        .paymentSucceeded(
                                ORDER_NUMBER,
                                request
                        );

        assertNotNull(
                response
        );

        /*
         * Same provider event + same order
         * is a harmless retry.
         *
         * Inventory must not be committed twice.
         */
        verifyNoInteractions(
                inventoryRepository
        );

        /*
         * Promotion must not be redeemed twice.
         */
        verifyNoInteractions(
                promotionRedemptionLifecycleService
        );

        /*
         * Existing provider event must not
         * be inserted again.
         */
        verify(
                paymentEventRepository,
                never()
        ).saveAndFlush(
                any(PaymentEvent.class)
        );
    }

    /*
     * =========================================================
     * SAME PROVIDER EVENT + DIFFERENT ORDER
     *
     * Event ID collision / fraud protection.
     * =========================================================
     */

    @Test
    void paymentSucceededShouldRejectProviderEventAlreadyBelongingToAnotherOrder() {

        UUID currentOrderId =
                UUID.randomUUID();

        UUID differentOrderId =
                UUID.randomUUID();

        Order currentOrder =
                org.mockito.Mockito.mock(
                        Order.class
                );

        Order eventOrder =
                org.mockito.Mockito.mock(
                        Order.class
                );

        PaymentEvent existingEvent =
                org.mockito.Mockito.mock(
                        PaymentEvent.class
                );

        when(
                orderRepository
                        .findByOrderNumberForUpdate(
                                ORDER_NUMBER
                        )
        ).thenReturn(
                Optional.of(
                        currentOrder
                )
        );

        stubSuccessfulRequest(
                "PayFast",
                "evt-conflict-001",
                ORDER_TOTAL,
                "ZAR"
        );

        when(
                paymentEventRepository
                        .findByProviderAndProviderEventId(
                                "payfast",
                                "evt-conflict-001"
                        )
        ).thenReturn(
                Optional.of(
                        existingEvent
                )
        );

        when(
                existingEvent.getOrder()
        ).thenReturn(
                eventOrder
        );

        when(
                eventOrder.getId()
        ).thenReturn(
                differentOrderId
        );

        when(
                currentOrder.getId()
        ).thenReturn(
                currentOrderId
        );

        assertThrows(
                PaymentEventConflictException.class,
                () ->
                        paymentLifecycleService
                                .paymentSucceeded(
                                        ORDER_NUMBER,
                                        request
                                )
        );

        /*
         * Conflict is detected before stock
         * or promotion state is touched.
         */
        verifyNoInteractions(
                inventoryRepository
        );

        verifyNoInteractions(
                promotionRedemptionLifecycleService
        );

        verify(
                paymentEventRepository,
                never()
        ).saveAndFlush(
                any(PaymentEvent.class)
        );
    }

    /*
     * =========================================================
     * ALREADY PAID + NEW PROVIDER EVENT
     *
     * This is NOT considered an ordinary retry.
     *
     * A new provider transaction identifier against
     * an already-paid order could represent a
     * duplicate charge.
     * =========================================================
     */

    @Test
    void paymentSucceededShouldRejectNewProviderEventForAlreadyPaidOrder() {

        Order order =
                pendingOrder();

        /*
         * Simulate an order that was successfully
         * settled previously.
         */
        order.markPaid();

        when(
                orderRepository
                        .findByOrderNumberForUpdate(
                                ORDER_NUMBER
                        )
        ).thenReturn(
                Optional.of(
                        order
                )
        );

        stubSuccessfulRequest(
                "payfast",
                "evt-second-success",
                ORDER_TOTAL,
                "ZAR"
        );

        /*
         * This is a NEW provider event ID.
         *
         * Therefore it is not the harmless
         * provider retry handled by the previous test.
         */
        when(
                paymentEventRepository
                        .findByProviderAndProviderEventId(
                                "payfast",
                                "evt-second-success"
                        )
        ).thenReturn(
                Optional.empty()
        );

        assertThrows(
                PaymentEventConflictException.class,
                () ->
                        paymentLifecycleService
                                .paymentSucceeded(
                                        ORDER_NUMBER,
                                        request
                                )
        );

        /*
         * Existing order remains PAID.
         */
        assertEquals(
                OrderStatus.PAID,
                order.getStatus()
        );

        /*
         * Critical:
         *
         * no inventory may be committed a
         * second time.
         */
        verifyNoInteractions(
                inventoryRepository
        );

        /*
         * No promotion lifecycle changes.
         */
        verifyNoInteractions(
                promotionRedemptionLifecycleService
        );

        /*
         * Suspicious second success is rejected
         * rather than silently recorded.
         */
        verify(
                paymentEventRepository,
                never()
        ).saveAndFlush(
                any(PaymentEvent.class)
        );
    }

    /*
     * =========================================================
     * HELPERS
     * =========================================================
     */

    private Order pendingOrder() {

        return new Order(
                user,
                ORDER_NUMBER,
                ORDER_TOTAL,
                BigDecimal.ZERO,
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
                "checkout-payment-001"
        );
    }

    private void stubSuccessfulRequest(
            String provider,
            String eventId,
            BigDecimal amount,
            String currency
    ) {

        when(
                request.provider()
        ).thenReturn(
                provider
        );

        when(
                request.eventId()
        ).thenReturn(
                eventId
        );

        when(
                request.amount()
        ).thenReturn(
                amount
        );

        when(
                request.currency()
        ).thenReturn(
                currency
        );
    }
}