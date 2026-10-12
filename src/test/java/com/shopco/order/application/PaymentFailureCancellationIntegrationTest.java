package com.shopco.order.application;

import com.shopco.catalog.domain.ProductVariant;
import com.shopco.inventory.domain.Inventory;
import com.shopco.inventory.repository.InventoryRepository;
import com.shopco.order.api.PaymentFailureRequest;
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

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentFailureCancellationIntegrationTest {

    private static final String EMAIL =
            "customer@example.com";

    private static final String ORDER_NUMBER =
            "SCO-PAYMENT-FAILURE-001";

    private static final BigDecimal ORDER_TOTAL =
            new BigDecimal("599.98");

    @Mock
    private UserRepository userRepository;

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
    private User user;

    @Mock
    private ProductVariant variant;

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
     * PAYMENT FAILURE
     *
     * PENDING_PAYMENT
     *      ↓
     * PAYMENT_FAILED
     *
     * Reserved stock is released.
     * Promotion reservation is released.
     * Provider failure event is persisted.
     * =========================================================
     */

    @Test
    void paymentFailedShouldReleaseInventoryMarkOrderFailedAndReleasePromotion() {

        Order order =
                pendingOrder();

        OrderItem orderItem =
                mock(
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
         * Checkout previously reserved 2.
         *
         * Before payment failure:
         *
         * on hand   = 10
         * reserved  = 2
         * available = 8
         */
        Inventory inventory =
                reservedInventory(
                        10,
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

        when(
                paymentEventRepository
                        .findByProviderAndProviderEventId(
                                "payfast",
                                "evt-failure-001"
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

        PaymentFailureRequest request =
                failureRequest(
                        " PayFast ",
                        " evt-failure-001 "
                );

        var response =
                paymentLifecycleService
                        .paymentFailed(
                                ORDER_NUMBER,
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
                OrderStatus.PAYMENT_FAILED,
                order.getStatus()
        );

        /*
         * ---------------------------------------------------------
         * INVENTORY RELEASE
         * ---------------------------------------------------------
         *
         * Failure does NOT reduce physical stock.
         *
         * Before:
         *
         * on hand   = 10
         * reserved  = 2
         * available = 8
         *
         * After:
         *
         * on hand   = 10
         * reserved  = 0
         * available = 10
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
         * ---------------------------------------------------------
         * PROMOTION RELEASE
         * ---------------------------------------------------------
         */

        verify(
                promotionRedemptionLifecycleService
        ).release(
                order
        );

        /*
         * ---------------------------------------------------------
         * PROVIDER EVENT
         * ---------------------------------------------------------
         */

        verify(
                paymentEventRepository
        ).findByProviderAndProviderEventId(
                "payfast",
                "evt-failure-001"
        );

        /*
         * Current implementation claims the
         * provider event before changing stock.
         */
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
     * DUPLICATE FAILURE EVENT
     *
     * Same provider + event ID + order
     * is a harmless retry.
     * =========================================================
     */

    @Test
    void paymentFailedShouldBeIdempotentForRepeatedProviderEvent() {

        UUID orderId =
                UUID.randomUUID();

        Order order =
                mock(
                        Order.class
                );

        Order eventOrder =
                mock(
                        Order.class
                );

        PaymentEvent existingEvent =
                mock(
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

        when(
                paymentEventRepository
                        .findByProviderAndProviderEventId(
                                "payfast",
                                "evt-failure-retry"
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

        PaymentFailureRequest request =
                failureRequest(
                        "PAYFAST",
                        "evt-failure-retry"
                );

        var response =
                paymentLifecycleService
                        .paymentFailed(
                                ORDER_NUMBER,
                                request
                        );

        assertNotNull(
                response
        );

        /*
         * Same failure event must not release
         * inventory twice.
         */
        verifyNoInteractions(
                inventoryRepository
        );

        /*
         * Promotion reservation must not be
         * released twice.
         */
        verifyNoInteractions(
                promotionRedemptionLifecycleService
        );

        /*
         * Existing provider event must not
         * be persisted again.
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
     * FAILURE EVENT BELONGING TO ANOTHER ORDER
     * =========================================================
     */

    @Test
    void paymentFailedShouldRejectProviderEventBelongingToAnotherOrder() {

        UUID currentOrderId =
                UUID.randomUUID();

        UUID differentOrderId =
                UUID.randomUUID();

        Order currentOrder =
                mock(
                        Order.class
                );

        Order eventOrder =
                mock(
                        Order.class
                );

        PaymentEvent existingEvent =
                mock(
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

        when(
                paymentEventRepository
                        .findByProviderAndProviderEventId(
                                "payfast",
                                "evt-failure-conflict"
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

        PaymentFailureRequest request =
                failureRequest(
                        "PayFast",
                        "evt-failure-conflict"
                );

        assertThrows(
                PaymentEventConflictException.class,
                () ->
                        paymentLifecycleService
                                .paymentFailed(
                                        ORDER_NUMBER,
                                        request
                                )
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
     * ALREADY FAILED + NEW FAILURE EVENT
     *
     * Stock and promotion have already been
     * released.
     *
     * Record the new provider event but do not
     * release resources again.
     * =========================================================
     */

    @Test
    void paymentFailedShouldRecordNewEventWithoutReleasingAgainWhenAlreadyFailed() {

        Order order =
                pendingOrder();

        order.markPaymentFailed();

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

        when(
                paymentEventRepository
                        .findByProviderAndProviderEventId(
                                "payfast",
                                "evt-failure-second"
                        )
        ).thenReturn(
                Optional.empty()
        );

        PaymentFailureRequest request =
                failureRequest(
                        "payfast",
                        "evt-failure-second"
                );

        var response =
                paymentLifecycleService
                        .paymentFailed(
                                ORDER_NUMBER,
                                request
                        );

        assertNotNull(
                response
        );

        assertEquals(
                OrderStatus.PAYMENT_FAILED,
                order.getStatus()
        );

        /*
         * Do not release stock again.
         */
        verifyNoInteractions(
                inventoryRepository
        );

        /*
         * Do not release promotion again.
         */
        verifyNoInteractions(
                promotionRedemptionLifecycleService
        );

        /*
         * New provider failure event is still
         * recorded.
         */
        verify(
                paymentEventRepository
        ).saveAndFlush(
                any(PaymentEvent.class)
        );
    }

    /*
     * =========================================================
     * PAID ORDER CANNOT FAIL PAYMENT
     * =========================================================
     */

    @Test
    void paymentFailedShouldRejectPaidOrder() {

        Order order =
                pendingOrder();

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

        when(
                paymentEventRepository
                        .findByProviderAndProviderEventId(
                                "payfast",
                                "evt-failure-after-paid"
                        )
        ).thenReturn(
                Optional.empty()
        );

        PaymentFailureRequest request =
                failureRequest(
                        "payfast",
                        "evt-failure-after-paid"
                );

        assertThrows(
                InvalidOrderStateException.class,
                () ->
                        paymentLifecycleService
                                .paymentFailed(
                                        ORDER_NUMBER,
                                        request
                                )
        );

        assertEquals(
                OrderStatus.PAID,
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
     * CUSTOMER CANCELLATION
     *
     * PENDING_PAYMENT
     *      ↓
     * CANCELLED
     *
     * Reserved stock is released.
     * Promotion reservation is released.
     * =========================================================
     */

    @Test
    void cancelShouldReleaseInventoryMarkOrderCancelledAndReleasePromotion() {

        Order order =
                pendingOrder();

        OrderItem orderItem =
                mock(
                        OrderItem.class
                );

        when(
                user.getId()
        ).thenReturn(
                userId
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

        Inventory inventory =
                reservedInventory(
                        10,
                        2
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

        /*
         * Verify that the service trims the
         * supplied order number.
         */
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

        var response =
                orderCancellationService
                        .cancel(
                                EMAIL,
                                "  " + ORDER_NUMBER + "  "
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
                OrderStatus.CANCELLED,
                order.getStatus()
        );

        /*
         * ---------------------------------------------------------
         * INVENTORY
         * ---------------------------------------------------------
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
         * ---------------------------------------------------------
         * PROMOTION
         * ---------------------------------------------------------
         */

        verify(
                promotionRedemptionLifecycleService
        ).release(
                order
        );

        verify(
                inventoryRepository
        ).findByVariantIdForUpdate(
                variantId
        );

        verify(
                orderRepository
        ).findByOrderNumberAndUserIdForUpdate(
                ORDER_NUMBER,
                userId
        );
    }

    /*
     * =========================================================
     * REPEATED CANCELLATION
     *
     * Cancellation is idempotent.
     * =========================================================
     */

    @Test
    void cancelShouldBeIdempotentWhenOrderIsAlreadyCancelled() {

        Order order =
                pendingOrder();

        order.cancel();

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

        var response =
                orderCancellationService
                        .cancel(
                                EMAIL,
                                ORDER_NUMBER
                        );

        assertNotNull(
                response
        );

        assertEquals(
                OrderStatus.CANCELLED,
                order.getStatus()
        );

        /*
         * Critical:
         *
         * do not release inventory twice.
         */
        verifyNoInteractions(
                inventoryRepository
        );

        /*
         * Promotion was already released
         * during the first cancellation.
         */
        verifyNoInteractions(
                promotionRedemptionLifecycleService
        );
    }

    /*
     * =========================================================
     * PAID ORDER CANNOT BE CANCELLED
     * =========================================================
     */

    @Test
    void cancelShouldRejectPaidOrder() {

        Order order =
                pendingOrder();

        order.markPaid();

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

        assertEquals(
                OrderStatus.PAID,
                order.getStatus()
        );

        verifyNoInteractions(
                inventoryRepository
        );

        verifyNoInteractions(
                promotionRedemptionLifecycleService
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
                "checkout-payment-failure-001"
        );
    }

    private Inventory reservedInventory(
            int quantityOnHand,
            int reservedQuantity
    ) {

        Inventory inventory =
                new Inventory(
                        variant,
                        quantityOnHand,
                        2
                );

        inventory.reserve(
                reservedQuantity
        );

        return inventory;
    }

    private PaymentFailureRequest failureRequest(
            String provider,
            String eventId
    ) {

        return new PaymentFailureRequest(
                provider,
                eventId
        );
    }
}