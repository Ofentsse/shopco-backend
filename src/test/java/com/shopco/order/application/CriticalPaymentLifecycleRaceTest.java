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
import com.shopco.shared.exception.InvalidOrderStateException;
import com.shopco.shared.exception.PaymentEventConflictException;
import com.shopco.user.domain.User;
import com.shopco.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CriticalPaymentLifecycleRaceTest {

    private static final String EMAIL =
            "customer@example.com";

    private static final String ORDER_NUMBER =
            "SCO-RACE-001";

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
    private UserRepository userRepository;

    @Mock
    private User user;

    @Mock
    private ProductVariant variant;

    @Mock
    private OrderItem orderItem;

    @Mock
    private PaymentSuccessRequest paymentSuccessRequest;

    private PaymentLifecycleService
            paymentLifecycleService;

    private OrderCancellationService
            orderCancellationService;

    private UUID userId;

    private UUID variantId;

    @BeforeEach
    void setUp() {

        userId =
                UUID.randomUUID();

        variantId =
                UUID.randomUUID();

        paymentLifecycleService =
                new PaymentLifecycleService(
                        orderRepository,
                        paymentEventRepository,
                        inventoryRepository,
                        promotionRedemptionLifecycleService
                );

        orderCancellationService =
                new OrderCancellationService(
                        userRepository,
                        orderRepository,
                        inventoryRepository,
                        promotionRedemptionLifecycleService
                );
    }

    /*
     * =========================================================
     * RACE 1
     *
     * Two provider callbacks both initially observe:
     *
     * provider event does not exist.
     *
     * Request A inserts first.
     * Request B then hits the database UNIQUE constraint.
     *
     * Request B must fail BEFORE:
     *
     * - inventory is committed
     * - order becomes PAID
     * - promotion becomes REDEEMED
     * =========================================================
     */

    @Test
    void duplicateProviderEventRaceShouldFailBeforeCommerceStateChanges() {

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

        stubPaymentSuccessRequest(
                "payfast",
                "evt-race-duplicate",
                ORDER_TOTAL,
                "ZAR"
        );

        /*
         * Initial existence check misses the event.
         *
         * This represents the window where another
         * transaction inserts the same provider
         * event immediately afterwards.
         */
        when(
                paymentEventRepository
                        .findByProviderAndProviderEventId(
                                "payfast",
                                "evt-race-duplicate"
                        )
        ).thenReturn(
                Optional.empty()
        );

        /*
         * The database uniqueness constraint wins
         * the race.
         */
        doThrow(
                new DataIntegrityViolationException(
                        "Duplicate provider event."
                )
        ).when(
                paymentEventRepository
        ).saveAndFlush(
                any(PaymentEvent.class)
        );

        assertThrows(
                PaymentEventConflictException.class,
                () ->
                        paymentLifecycleService
                                .paymentSucceeded(
                                        ORDER_NUMBER,
                                        paymentSuccessRequest
                                )
        );

        /*
         * Order must remain unsettled.
         */
        assertEquals(
                OrderStatus.PENDING_PAYMENT,
                order.getStatus()
        );

        /*
         * saveEvent() occurs before inventory
         * settlement.
         *
         * Therefore the losing callback cannot
         * commit stock.
         */
        verifyNoInteractions(
                inventoryRepository
        );

        /*
         * Promotion must also remain untouched.
         */
        verifyNoInteractions(
                promotionRedemptionLifecycleService
        );

        verify(
                paymentEventRepository
        ).saveAndFlush(
                any(PaymentEvent.class)
        );
    }

    /*
     * =========================================================
     * RACE 2
     *
     * PAYMENT WINS
     *
     * payment:
     * PENDING_PAYMENT -> PAID
     *
     * cancellation arrives afterwards.
     *
     * Cancellation must lose and may not release
     * inventory that has already been committed.
     * =========================================================
     */

    @Test
    void cancellationShouldLoseWhenPaymentCompletesFirst() {

        Order order =
                pendingOrderWithItem();

        Inventory inventory =
                reservedInventory();

        /*
         * ---------------------------------------------------------
         * PAYMENT REQUEST WINS
         * ---------------------------------------------------------
         */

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

        stubPaymentSuccessRequest(
                "payfast",
                "evt-payment-wins",
                ORDER_TOTAL,
                "ZAR"
        );

        when(
                paymentEventRepository
                        .findByProviderAndProviderEventId(
                                "payfast",
                                "evt-payment-wins"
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

        paymentLifecycleService
                .paymentSucceeded(
                        ORDER_NUMBER,
                        paymentSuccessRequest
                );

        /*
         * Payment settled successfully.
         */
        assertEquals(
                OrderStatus.PAID,
                order.getStatus()
        );

        /*
         * Reserved stock became a real sale.
         *
         * Before:
         *
         * on hand  = 10
         * reserved = 2
         *
         * After payment:
         *
         * on hand  = 8
         * reserved = 0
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

        verify(
                promotionRedemptionLifecycleService
        ).redeem(
                order
        );

        /*
         * ---------------------------------------------------------
         * CANCELLATION ARRIVES AFTER PAYMENT
         * ---------------------------------------------------------
         */

        when(
                user.getId()
        ).thenReturn(
                userId
        );

        when(
                userRepository
                        .findByEmailIgnoreCase(
                                EMAIL
                        )
        ).thenReturn(
                Optional.of(
                        user
                )
        );

        when(
                orderRepository
                        .findByOrderNumberAndUserIdForUpdate(
                                ORDER_NUMBER,
                                userId
                        )
        ).thenReturn(
                Optional.of(
                        order
                )
        );

        assertThrows(
                InvalidOrderStateException.class,
                () ->
                        orderCancellationService
                                .cancel(
                                        EMAIL,
                                        ORDER_NUMBER
                                )
        );

        /*
         * Payment remains authoritative.
         */
        assertEquals(
                OrderStatus.PAID,
                order.getStatus()
        );

        /*
         * Cancellation must not restore sold stock.
         */
        assertEquals(
                8,
                inventory.getQuantityOnHand()
        );

        assertEquals(
                0,
                inventory.getQuantityReserved()
        );

        /*
         * Promotion must not be released after
         * successful redemption.
         */
        verify(
                promotionRedemptionLifecycleService,
                never()
        ).release(
                order
        );

        /*
         * Inventory lock was used only by payment.
         */
        verify(
                inventoryRepository,
                times(1)
        ).findByVariantIdForUpdate(
                variantId
        );
    }

    /*
     * =========================================================
     * RACE 3
     *
     * CANCELLATION WINS
     *
     * cancellation:
     * PENDING_PAYMENT -> CANCELLED
     *
     * payment callback arrives afterwards.
     *
     * Late payment may not revive the order or
     * consume inventory.
     * =========================================================
     */

    @Test
    void latePaymentShouldLoseWhenCancellationCompletesFirst() {

        Order order =
                pendingOrderWithItem();

        Inventory inventory =
                reservedInventory();

        /*
         * ---------------------------------------------------------
         * CANCELLATION WINS
         * ---------------------------------------------------------
         */

        when(
                user.getId()
        ).thenReturn(
                userId
        );

        when(
                userRepository
                        .findByEmailIgnoreCase(
                                EMAIL
                        )
        ).thenReturn(
                Optional.of(
                        user
                )
        );

        when(
                orderRepository
                        .findByOrderNumberAndUserIdForUpdate(
                                ORDER_NUMBER,
                                userId
                        )
        ).thenReturn(
                Optional.of(
                        order
                )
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

        orderCancellationService
                .cancel(
                        EMAIL,
                        ORDER_NUMBER
                );

        assertEquals(
                OrderStatus.CANCELLED,
                order.getStatus()
        );

        /*
         * Reservation was released.
         *
         * Physical stock was never consumed.
         */
        assertEquals(
                10,
                inventory.getQuantityOnHand()
        );

        assertEquals(
                0,
                inventory.getQuantityReserved()
        );

        assertEquals(
                10,
                inventory.getAvailableQuantity()
        );

        verify(
                promotionRedemptionLifecycleService
        ).release(
                order
        );

        /*
         * ---------------------------------------------------------
         * PAYMENT ARRIVES AFTER CANCELLATION
         * ---------------------------------------------------------
         */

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

        stubPaymentSuccessRequest(
                "payfast",
                "evt-late-payment",
                ORDER_TOTAL,
                "ZAR"
        );

        when(
                paymentEventRepository
                        .findByProviderAndProviderEventId(
                                "payfast",
                                "evt-late-payment"
                        )
        ).thenReturn(
                Optional.empty()
        );

        assertThrows(
                InvalidOrderStateException.class,
                () ->
                        paymentLifecycleService
                                .paymentSucceeded(
                                        ORDER_NUMBER,
                                        paymentSuccessRequest
                                )
        );

        /*
         * Late success cannot revive a cancelled
         * purchase.
         */
        assertEquals(
                OrderStatus.CANCELLED,
                order.getStatus()
        );

        /*
         * Stock remains fully available.
         */
        assertEquals(
                10,
                inventory.getQuantityOnHand()
        );

        assertEquals(
                0,
                inventory.getQuantityReserved()
        );

        assertEquals(
                10,
                inventory.getAvailableQuantity()
        );

        /*
         * Only cancellation was allowed to touch
         * inventory.
         */
        verify(
                inventoryRepository,
                times(1)
        ).findByVariantIdForUpdate(
                variantId
        );

        /*
         * Late payment is rejected before claiming
         * a new payment event.
         */
        verify(
                paymentEventRepository,
                never()
        ).saveAndFlush(
                any(PaymentEvent.class)
        );

        /*
         * Released promotion must not be redeemed.
         */
        verify(
                promotionRedemptionLifecycleService,
                never()
        ).redeem(
                order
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
                "race-checkout-001"
        );
    }

    private Order pendingOrderWithItem() {

        Order order =
                pendingOrder();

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

        return order;
    }

    private Inventory reservedInventory() {

        Inventory inventory =
                new Inventory(
                        variant,
                        10,
                        2
                );

        inventory.reserve(
                2
        );

        return inventory;
    }

    private void stubPaymentSuccessRequest(
            String provider,
            String eventId,
            BigDecimal amount,
            String currency
    ) {

        when(
                paymentSuccessRequest.provider()
        ).thenReturn(
                provider
        );

        when(
                paymentSuccessRequest.eventId()
        ).thenReturn(
                eventId
        );

        when(
                paymentSuccessRequest.amount()
        ).thenReturn(
                amount
        );

        when(
                paymentSuccessRequest.currency()
        ).thenReturn(
                currency
        );
    }
}