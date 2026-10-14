package com.shopco.order.application;

import com.shopco.catalog.domain.ProductVariant;
import com.shopco.inventory.domain.Inventory;
import com.shopco.inventory.repository.InventoryRepository;
import com.shopco.order.api.OrderStatusResponse;
import com.shopco.order.api.PaymentFailureRequest;
import com.shopco.order.api.PaymentSuccessRequest;
import com.shopco.order.domain.Order;
import com.shopco.order.domain.OrderItem;
import com.shopco.order.domain.OrderStatus;
import com.shopco.order.domain.PaymentEvent;
import com.shopco.order.domain.PaymentEventType;
import com.shopco.order.repository.OrderRepository;
import com.shopco.order.repository.PaymentEventRepository;
import com.shopco.promotion.application.PromotionRedemptionLifecycleService;
import com.shopco.shared.exception.InvalidOrderStateException;
import com.shopco.shared.exception.OrderNotFoundException;
import com.shopco.shared.exception.PaymentAmountMismatchException;
import com.shopco.shared.exception.PaymentEventConflictException;
import com.shopco.user.domain.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for payment settlement, retry safety, reservation consistency,
 * and provider-event validation. The persistence unique constraint and DB
 * transaction rollback remain integration-test responsibilities.
 */
@ExtendWith(MockitoExtension.class)
class PaymentLifecycleServiceTest {

    private static final String ORDER_NUMBER = "SHOP-1001";
    private static final String EVENT_ID = "pf-123";
    private static final UUID ORDER_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID VARIANT_A =
            UUID.fromString("00000000-0000-0000-0000-000000000010");
    private static final UUID VARIANT_B =
            UUID.fromString("00000000-0000-0000-0000-000000000020");

    @Mock private OrderRepository orderRepository;
    @Mock private PaymentEventRepository paymentEventRepository;
    @Mock private InventoryRepository inventoryRepository;
    @Mock private PromotionRedemptionLifecycleService promotionRedemptionLifecycleService;
    @InjectMocks private PaymentLifecycleService service;

    @Test
    void successfulPaymentCommitsReservedInventoryAndRedeemsPromotion() {
        Order order = pendingOrder();
        Inventory stock = addReservedItem(order, VARIANT_A, 2);
        findOrder(order);
        when(inventoryRepository.findByVariantIdForUpdate(VARIANT_A))
                .thenReturn(Optional.of(stock));

        OrderStatusResponse response = service.paymentSucceeded(ORDER_NUMBER, success());

        assertEquals(OrderStatus.PAID, order.getStatus());
        assertEquals(OrderStatus.PAID, response.status());
        assertEquals(8, stock.getQuantityOnHand());
        assertEquals(0, stock.getQuantityReserved());
        verify(promotionRedemptionLifecycleService).redeem(order);
        verify(promotionRedemptionLifecycleService, never()).release(any());
        PaymentEvent event = savedEvent();
        assertSame(order, event.getOrder());
        assertEquals(PaymentEventType.PAYMENT_SUCCEEDED, event.getEventType());
        assertEquals("payfast", event.getProvider());
        assertEquals(EVENT_ID, event.getProviderEventId());
    }

    @Test
    void failedPaymentReleasesReservationWithoutIncreasingPhysicalStock() {
        Order order = pendingOrder();
        Inventory stock = addReservedItem(order, VARIANT_A, 2);
        findOrder(order);
        when(inventoryRepository.findByVariantIdForUpdate(VARIANT_A))
                .thenReturn(Optional.of(stock));

        OrderStatusResponse response = service.paymentFailed(ORDER_NUMBER, failure());

        assertEquals(OrderStatus.PAYMENT_FAILED, order.getStatus());
        assertEquals(OrderStatus.PAYMENT_FAILED, response.status());
        assertEquals(10, stock.getQuantityOnHand());
        assertEquals(0, stock.getQuantityReserved());
        verify(promotionRedemptionLifecycleService).release(order);
        verify(promotionRedemptionLifecycleService, never()).redeem(any());
        PaymentEvent event = savedEvent();
        assertEquals(PaymentEventType.PAYMENT_FAILED, event.getEventType());
        assertEquals("payfast", event.getProvider());
        assertEquals(EVENT_ID, event.getProviderEventId());
    }

    @Test
    void successfulPaymentLocksInventoryInDeterministicVariantOrder() {
        Order order = pendingOrder();
        Inventory b = addReservedItem(order, VARIANT_B, 1);
        Inventory a = addReservedItem(order, VARIANT_A, 2);
        findOrder(order);
        when(inventoryRepository.findByVariantIdForUpdate(VARIANT_A)).thenReturn(Optional.of(a));
        when(inventoryRepository.findByVariantIdForUpdate(VARIANT_B)).thenReturn(Optional.of(b));

        service.paymentSucceeded(ORDER_NUMBER, success());

        InOrder orderOfLocks = inOrder(inventoryRepository);
        orderOfLocks.verify(inventoryRepository).findByVariantIdForUpdate(VARIANT_A);
        orderOfLocks.verify(inventoryRepository).findByVariantIdForUpdate(VARIANT_B);
        assertEquals(0, a.getQuantityReserved());
        assertEquals(0, b.getQuantityReserved());
    }

    @Test
    void failedPaymentLocksInventoryInDeterministicVariantOrder() {
        Order order = pendingOrder();
        Inventory b = addReservedItem(order, VARIANT_B, 1);
        Inventory a = addReservedItem(order, VARIANT_A, 2);
        findOrder(order);
        when(inventoryRepository.findByVariantIdForUpdate(VARIANT_A)).thenReturn(Optional.of(a));
        when(inventoryRepository.findByVariantIdForUpdate(VARIANT_B)).thenReturn(Optional.of(b));

        service.paymentFailed(ORDER_NUMBER, failure());

        InOrder orderOfLocks = inOrder(inventoryRepository);
        orderOfLocks.verify(inventoryRepository).findByVariantIdForUpdate(VARIANT_A);
        orderOfLocks.verify(inventoryRepository).findByVariantIdForUpdate(VARIANT_B);
        assertEquals(0, a.getQuantityReserved());
        assertEquals(0, b.getQuantityReserved());
    }

    @Test
    void successfulPaymentWithNoItemsStillRecordsEventAndUpdatesOrder() {
        Order order = pendingOrder();
        findOrder(order);
        OrderStatusResponse response = service.paymentSucceeded(ORDER_NUMBER, success());
        assertEquals(OrderStatus.PAID, response.status());
        verifyNoInteractions(inventoryRepository);
        verify(promotionRedemptionLifecycleService).redeem(order);
        assertEquals(PaymentEventType.PAYMENT_SUCCEEDED, savedEvent().getEventType());
    }

    @Test
    void failedPaymentWithNoItemsStillRecordsEventAndUpdatesOrder() {
        Order order = pendingOrder();
        findOrder(order);
        OrderStatusResponse response = service.paymentFailed(ORDER_NUMBER, failure());
        assertEquals(OrderStatus.PAYMENT_FAILED, response.status());
        verifyNoInteractions(inventoryRepository);
        verify(promotionRedemptionLifecycleService).release(order);
        assertEquals(PaymentEventType.PAYMENT_FAILED, savedEvent().getEventType());
    }

    @Test
    void successfulPaymentRejectsMissingInventory() {
        Order order = pendingOrder();
        addReservedItem(order, VARIANT_A, 2);
        findOrder(order);
        assertThrows(IllegalStateException.class,
                () -> service.paymentSucceeded(ORDER_NUMBER, success()));
        assertEquals(OrderStatus.PENDING_PAYMENT, order.getStatus());
        verify(promotionRedemptionLifecycleService, never()).redeem(any());
    }

    @Test
    void failedPaymentRejectsMissingInventory() {
        Order order = pendingOrder();
        addReservedItem(order, VARIANT_A, 2);
        findOrder(order);
        assertThrows(IllegalStateException.class,
                () -> service.paymentFailed(ORDER_NUMBER, failure()));
        assertEquals(OrderStatus.PENDING_PAYMENT, order.getStatus());
        verify(promotionRedemptionLifecycleService, never()).release(any());
    }

    @Test
    void repeatedSuccessfulEventForSameOrderIsIdempotent() {
        Order order = pendingOrder();
        findOrder(order);
        when(paymentEventRepository.findByProviderAndProviderEventId("payfast", EVENT_ID))
                .thenReturn(Optional.of(existingEvent(order, PaymentEventType.PAYMENT_SUCCEEDED)));

        OrderStatusResponse response = service.paymentSucceeded(ORDER_NUMBER, success());

        assertEquals(OrderStatus.PENDING_PAYMENT, response.status());
        verify(paymentEventRepository, never()).saveAndFlush(any());
        verifyNoInteractions(inventoryRepository, promotionRedemptionLifecycleService);
    }

    @Test
    void repeatedFailedEventForSameOrderIsIdempotent() {
        Order order = pendingOrder();
        findOrder(order);
        when(paymentEventRepository.findByProviderAndProviderEventId("payfast", EVENT_ID))
                .thenReturn(Optional.of(existingEvent(order, PaymentEventType.PAYMENT_FAILED)));

        OrderStatusResponse response = service.paymentFailed(ORDER_NUMBER, failure());

        assertEquals(OrderStatus.PENDING_PAYMENT, response.status());
        verify(paymentEventRepository, never()).saveAndFlush(any());
        verifyNoInteractions(inventoryRepository, promotionRedemptionLifecycleService);
    }

    @Test
    void successfulEventIdCannotBeReusedForDifferentOrder() {
        Order order = pendingOrder();
        Order other = pendingOrder("SHOP-OTHER", UUID.randomUUID());
        findOrder(order);
        when(paymentEventRepository.findByProviderAndProviderEventId("payfast", EVENT_ID))
                .thenReturn(Optional.of(existingEvent(other, PaymentEventType.PAYMENT_SUCCEEDED)));

        assertThrows(PaymentEventConflictException.class,
                () -> service.paymentSucceeded(ORDER_NUMBER, success()));
        verifyNoInteractions(inventoryRepository, promotionRedemptionLifecycleService);
    }

    @Test
    void failedEventIdCannotBeReusedForDifferentOrder() {
        Order order = pendingOrder();
        Order other = pendingOrder("SHOP-OTHER", UUID.randomUUID());
        findOrder(order);
        when(paymentEventRepository.findByProviderAndProviderEventId("payfast", EVENT_ID))
                .thenReturn(Optional.of(existingEvent(other, PaymentEventType.PAYMENT_FAILED)));

        assertThrows(PaymentEventConflictException.class,
                () -> service.paymentFailed(ORDER_NUMBER, failure()));
        verifyNoInteractions(inventoryRepository, promotionRedemptionLifecycleService);
    }

    @Test
    void paidOrderRejectsPreviouslyUnseenSuccessfulEvent() {
        Order order = pendingOrder();
        order.markPaid();
        findOrder(order);
        assertThrows(PaymentEventConflictException.class,
                () -> service.paymentSucceeded(ORDER_NUMBER, success()));
        verify(paymentEventRepository, never()).saveAndFlush(any());
    }

    @Test
    void cancelledOrderCannotBeRevivedBySuccessfulPayment() {
        Order order = pendingOrder();
        order.cancel();
        findOrder(order);
        assertThrows(InvalidOrderStateException.class,
                () -> service.paymentSucceeded(ORDER_NUMBER, success()));
        verify(paymentEventRepository, never()).saveAndFlush(any());
    }

    @Test
    void failedOrderCannotBeRevivedBySuccessfulPayment() {
        Order order = pendingOrder();
        order.markPaymentFailed();
        findOrder(order);
        assertThrows(InvalidOrderStateException.class,
                () -> service.paymentSucceeded(ORDER_NUMBER, success()));
        verify(paymentEventRepository, never()).saveAndFlush(any());
    }

    @Test
    void paidOrderCannotFailPayment() {
        Order order = pendingOrder();
        order.markPaid();
        findOrder(order);
        assertThrows(InvalidOrderStateException.class,
                () -> service.paymentFailed(ORDER_NUMBER, failure()));
        verify(paymentEventRepository, never()).saveAndFlush(any());
    }

    @Test
    void alreadyFailedOrderRecordsNewFailureWithoutReleasingStockTwice() {
        Order order = pendingOrder();
        order.markPaymentFailed();
        findOrder(order);
        OrderStatusResponse response = service.paymentFailed(ORDER_NUMBER, failure());
        assertEquals(OrderStatus.PAYMENT_FAILED, response.status());
        assertEquals(PaymentEventType.PAYMENT_FAILED, savedEvent().getEventType());
        verifyNoInteractions(inventoryRepository, promotionRedemptionLifecycleService);
    }

    @Test
    void cancelledOrderRecordsNewFailureWithoutReleasingStockTwice() {
        Order order = pendingOrder();
        order.cancel();
        findOrder(order);
        OrderStatusResponse response = service.paymentFailed(ORDER_NUMBER, failure());
        assertEquals(OrderStatus.CANCELLED, response.status());
        assertEquals(PaymentEventType.PAYMENT_FAILED, savedEvent().getEventType());
        verifyNoInteractions(inventoryRepository, promotionRedemptionLifecycleService);
    }

    @Test
    void mismatchedPaymentAmountIsRejectedBeforeRecordingEvent() {
        findOrder(pendingOrder());
        assertThrows(PaymentAmountMismatchException.class,
                () -> service.paymentSucceeded(ORDER_NUMBER,
                        new PaymentSuccessRequest("payfast", EVENT_ID, new BigDecimal("109.99"), "ZAR")));
        verify(paymentEventRepository, never()).saveAndFlush(any());
    }

    @Test
    void mismatchedCurrencyIsRejectedBeforeRecordingEvent() {
        findOrder(pendingOrder());
        assertThrows(PaymentAmountMismatchException.class,
                () -> service.paymentSucceeded(ORDER_NUMBER,
                        new PaymentSuccessRequest("payfast", EVENT_ID, new BigDecimal("110.00"), "USD")));
        verify(paymentEventRepository, never()).saveAndFlush(any());
    }

    @Test
    void nullSuccessfulPaymentRequestIsRejected() {
        assertThrows(PaymentAmountMismatchException.class,
                () -> service.paymentSucceeded(ORDER_NUMBER, null));
        verifyNoInteractions(orderRepository, paymentEventRepository);
    }

    @Test
    void nullPaymentAmountIsRejected() {
        findOrder(pendingOrder());
        assertThrows(PaymentAmountMismatchException.class,
                () -> service.paymentSucceeded(ORDER_NUMBER,
                        new PaymentSuccessRequest("payfast", EVENT_ID, null, "ZAR")));
    }

    @Test
    void negativePaymentAmountIsRejected() {
        findOrder(pendingOrder());
        assertThrows(PaymentAmountMismatchException.class,
                () -> service.paymentSucceeded(ORDER_NUMBER,
                        new PaymentSuccessRequest("payfast", EVENT_ID, new BigDecimal("-1.00"), "ZAR")));
    }

    @Test
    void tooManyNonzeroDecimalPlacesAreRejected() {
        findOrder(pendingOrder());
        assertThrows(PaymentAmountMismatchException.class,
                () -> service.paymentSucceeded(ORDER_NUMBER,
                        new PaymentSuccessRequest("payfast", EVENT_ID, new BigDecimal("110.001"), "ZAR")));
    }

    @Test
    void trailingZeroDecimalPlacesAreNormalized() {
        Order order = pendingOrder();
        findOrder(order);
        OrderStatusResponse response = service.paymentSucceeded(ORDER_NUMBER,
                new PaymentSuccessRequest("payfast", EVENT_ID, new BigDecimal("110.000"), "ZAR"));
        assertEquals(OrderStatus.PAID, response.status());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "ZA", "ZARR"})
    void invalidCurrenciesAreRejected(String currency) {
        findOrder(pendingOrder());
        assertThrows(PaymentAmountMismatchException.class,
                () -> service.paymentSucceeded(ORDER_NUMBER,
                        new PaymentSuccessRequest("payfast", EVENT_ID, new BigDecimal("110.00"), currency)));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" \t "})
    void blankOrMissingProvidersAreRejected(String provider) {
        findOrder(pendingOrder());
        assertThrows(IllegalArgumentException.class,
                () -> service.paymentFailed(ORDER_NUMBER, new PaymentFailureRequest(provider, EVENT_ID)));
    }

    @Test
    void providerLongerThan50CharactersIsRejected() {
        findOrder(pendingOrder());
        assertThrows(IllegalArgumentException.class,
                () -> service.paymentSucceeded(ORDER_NUMBER,
                        new PaymentSuccessRequest("a".repeat(51), EVENT_ID, new BigDecimal("110"), "ZAR")));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" \t "})
    void blankOrMissingEventIdsAreRejected(String eventId) {
        findOrder(pendingOrder());
        assertThrows(IllegalArgumentException.class,
                () -> service.paymentFailed(ORDER_NUMBER, new PaymentFailureRequest("payfast", eventId)));
    }

    @Test
    void eventIdLongerThan150CharactersIsRejected() {
        findOrder(pendingOrder());
        assertThrows(IllegalArgumentException.class,
                () -> service.paymentSucceeded(ORDER_NUMBER,
                        new PaymentSuccessRequest("payfast", "a".repeat(151), new BigDecimal("110"), "ZAR")));
    }

    @Test
    void missingOrderIsRejected() {
        assertThrows(OrderNotFoundException.class,
                () -> service.paymentSucceeded("MISSING", success()));
        verify(orderRepository).findByOrderNumberForUpdate("MISSING");
    }

    @Test
    void blankOrderNumberIsRejected() {
        assertThrows(OrderNotFoundException.class,
                () -> service.paymentFailed("  ", failure()));
        verifyNoInteractions(orderRepository);
    }

    @Test
    void nullOrderNumberIsRejected() {
        assertThrows(OrderNotFoundException.class,
                () -> service.paymentSucceeded(null, success()));
        verifyNoInteractions(orderRepository);
    }

    @Test
    void orderNumberProviderAndEventIdAreNormalized() {
        Order order = pendingOrder();
        findOrder(order);
        service.paymentSucceeded("  " + ORDER_NUMBER + "  ",
                new PaymentSuccessRequest("  PayFast ", "  " + EVENT_ID + "  ",
                        new BigDecimal("110.0"), " zar "));
        verify(orderRepository).findByOrderNumberForUpdate(ORDER_NUMBER);
        PaymentEvent event = savedEvent();
        assertEquals("payfast", event.getProvider());
        assertEquals(EVENT_ID, event.getProviderEventId());
    }

    @Test
    void failedPaymentNormalizesProviderAndEventId() {
        findOrder(pendingOrder());
        service.paymentFailed(ORDER_NUMBER, new PaymentFailureRequest("  PayFast ", "  " + EVENT_ID + "  "));
        PaymentEvent event = savedEvent();
        assertEquals("payfast", event.getProvider());
        assertEquals(EVENT_ID, event.getProviderEventId());
    }

    @Test
    void successfulEventUniqueConstraintViolationBecomesConflict() {
        Order order = pendingOrder();
        findOrder(order);
        when(paymentEventRepository.saveAndFlush(any(PaymentEvent.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate event"));
        assertThrows(PaymentEventConflictException.class,
                () -> service.paymentSucceeded(ORDER_NUMBER, success()));
        assertEquals(OrderStatus.PENDING_PAYMENT, order.getStatus());
        verifyNoInteractions(inventoryRepository, promotionRedemptionLifecycleService);
    }

    @Test
    void failedEventUniqueConstraintViolationBecomesConflict() {
        Order order = pendingOrder();
        findOrder(order);
        when(paymentEventRepository.saveAndFlush(any(PaymentEvent.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate event"));
        assertThrows(PaymentEventConflictException.class,
                () -> service.paymentFailed(ORDER_NUMBER, failure()));
        assertEquals(OrderStatus.PENDING_PAYMENT, order.getStatus());
        verifyNoInteractions(inventoryRepository, promotionRedemptionLifecycleService);
    }

    private Order pendingOrder() {
        return pendingOrder(ORDER_NUMBER, ORDER_ID);
    }

    private Order pendingOrder(String orderNumber, UUID id) {
        Order order = new Order(
                mock(User.class), orderNumber,
                new BigDecimal("100.00"), new BigDecimal("10.00"), "ZAR",
                "Test", "Customer", "0123456789", "1 Main Street", null,
                "Johannesburg", "Gauteng", "2000", "South Africa", "checkout-key"
        );
        ReflectionTestUtils.setField(order, "id", id);
        return order;
    }

    private void findOrder(Order order) {
        when(orderRepository.findByOrderNumberForUpdate(order.getOrderNumber()))
                .thenReturn(Optional.of(order));
    }

    private Inventory addReservedItem(Order order, UUID variantId, int quantity) {
        ProductVariant variant = mock(ProductVariant.class);
        when(variant.getId()).thenReturn(variantId);
        Inventory stock = new Inventory(variant, 10, 1);
        stock.reserve(quantity);
        order.addItem(new OrderItem(order, variant, "Product", "product", "SKU-1",
                null, null, quantity, new BigDecimal("10.00")));
        return stock;
    }

    private PaymentSuccessRequest success() {
        return new PaymentSuccessRequest("payfast", EVENT_ID, new BigDecimal("110.00"), "ZAR");
    }

    private PaymentFailureRequest failure() {
        return new PaymentFailureRequest("payfast", EVENT_ID);
    }

    private PaymentEvent existingEvent(Order order, PaymentEventType eventType) {
        return new PaymentEvent(order, "payfast", EVENT_ID, eventType,
                new BigDecimal("110.00"), "ZAR");
    }

    private PaymentEvent savedEvent() {
        ArgumentCaptor<PaymentEvent> captor = ArgumentCaptor.forClass(PaymentEvent.class);
        verify(paymentEventRepository).saveAndFlush(captor.capture());
        return captor.getValue();
    }
}
