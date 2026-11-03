package com.shopco.admin.order.application;

import com.shopco.admin.audit.application.AdminAuditService;
import com.shopco.admin.order.api.AdminOrderResponse;
import com.shopco.admin.order.repository.AdminOrderRepository;
import com.shopco.catalog.domain.ProductVariant;
import com.shopco.inventory.domain.Inventory;
import com.shopco.inventory.repository.InventoryRepository;
import com.shopco.order.domain.Order;
import com.shopco.order.domain.OrderItem;
import com.shopco.order.domain.OrderStatus;
import com.shopco.order.repository.OrderRepository;
import com.shopco.promotion.domain.PromotionRedemption;
import com.shopco.promotion.repository.PromotionRedemptionRepository;
import com.shopco.shared.exception.InvalidOrderStateException;
import com.shopco.shared.exception.InventoryNotFoundException;
import com.shopco.shared.exception.OrderNotFoundException;
import com.shopco.user.domain.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for administrative order retrieval and cancellation.
 * Uses real Order, OrderItem, and Inventory domain behaviour; no database,
 * Docker container, or Spring application context is needed.
 * Transaction rollback and concurrency guarantees require separate integration tests.
 */
@ExtendWith(MockitoExtension.class)
class AdminOrderServiceTest {

    private static final UUID ORDER_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000111");
    private static final UUID VARIANT_A =
            UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID VARIANT_B =
            UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final String ORDER_NUMBER = "SHOP-2026-0111";
    private static final String ACTOR = "admin@shopco.test";
    private static final String REQUEST_ID = "req-admin-111";
    private static final Instant CREATED_AT =
            Instant.parse("2026-10-01T10:15:30Z");

    @Mock
    private AdminOrderRepository adminOrderRepository;
    @Mock
    private OrderRepository orderRepository;
    @Mock
    private InventoryRepository inventoryRepository;
    @Mock
    private PromotionRedemptionRepository promotionRedemptionRepository;
    @Mock
    private AdminAuditService auditService;

    private AdminOrderService service;

    @BeforeEach
    void setUp() {
        service = new AdminOrderService(
                adminOrderRepository, orderRepository, inventoryRepository,
                promotionRedemptionRepository, auditService);
    }

    // -------------------- Read-only operations --------------------

    @Test
    void findAll_normalizesLowercaseStatusAndPreservesPagination() {
        Pageable pageable = PageRequest.of(1, 5);
        Order order = pendingOrder(null);
        // Page 1 starts after 5 orders; one result on the last page
        // means 6 total orders, not 8.
        when(adminOrderRepository.findAllForAdmin("PENDING_PAYMENT", pageable))
                .thenReturn(new PageImpl<>(List.of(order), pageable, 6));

        Page<AdminOrderResponse> result = service.findAll("  pending_payment  ", pageable);

        assertEquals(6, result.getTotalElements());
        assertEquals(1, result.getNumber());
        assertEquals(ORDER_NUMBER, result.getContent().getFirst().orderNumber());
        verify(adminOrderRepository).findAllForAdmin("PENDING_PAYMENT", pageable);
    }

    @Test
    void findAll_nullStatusMeansNoFilter() {
        Pageable pageable = PageRequest.of(0, 10);
        when(adminOrderRepository.findAllForAdmin(isNull(), eq(pageable)))
                .thenReturn(Page.empty(pageable));

        assertTrue(service.findAll(null, pageable).isEmpty());
        verify(adminOrderRepository).findAllForAdmin(null, pageable);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "   "})
    void findAll_blankStatusMeansNoFilter(String status) {
        Pageable pageable = PageRequest.of(0, 10);
        when(adminOrderRepository.findAllForAdmin(isNull(), eq(pageable)))
                .thenReturn(Page.empty(pageable));

        assertTrue(service.findAll(status, pageable).isEmpty());
    }

    @Test
    void findAll_mapsOrderAndItemsToAdminResponse() {
        Pageable pageable = PageRequest.of(0, 10);
        Order order = pendingOrder(null);
        order.addItem(item(order, VARIANT_A, "TEE-001", 2, "25.00"));
        when(adminOrderRepository.findAllForAdmin(null, pageable))
                .thenReturn(new PageImpl<>(List.of(order), pageable, 1));

        AdminOrderResponse result = service.findAll(null, pageable).getContent().getFirst();

        assertEquals(ORDER_ID, result.id());
        assertEquals(ORDER_NUMBER, result.orderNumber());
        assertEquals("PENDING_PAYMENT", result.status());
        assertEquals(new BigDecimal("100.00"), result.subtotal());
        assertEquals(new BigDecimal("10.00"), result.shippingFee());
        assertEquals(new BigDecimal("110.00"), result.totalAmount());
        assertEquals("ZAR", result.currency());
        assertEquals(CREATED_AT, result.createdAt());
        assertEquals(1, result.items().size());
        assertEquals("Test Shirt", result.items().getFirst().productName());
        assertEquals("TEE-001", result.items().getFirst().sku());
        assertEquals("Black", result.items().getFirst().colour());
        assertEquals("M", result.items().getFirst().size());
        assertEquals(2, result.items().getFirst().quantity());
        assertEquals(new BigDecimal("25.00"), result.items().getFirst().unitPrice());
        assertEquals(new BigDecimal("50.00"), result.items().getFirst().lineTotal());
    }

    @Test
    void findAll_emptyRepositoryResultIsEmpty() {
        Pageable pageable = PageRequest.of(0, 10);
        when(adminOrderRepository.findAllForAdmin(null, pageable))
                .thenReturn(Page.empty(pageable));

        assertTrue(service.findAll(null, pageable).getContent().isEmpty());
    }

    @Test
    void findByOrderNumber_trimsWhitespaceAndMapsResponse() {
        Order order = pendingOrder("SAVE5");
        when(adminOrderRepository.findByOrderNumber(ORDER_NUMBER))
                .thenReturn(Optional.of(order));

        AdminOrderResponse result = service.findByOrderNumber("  " + ORDER_NUMBER + "  ");

        assertEquals(ORDER_ID, result.id());
        assertEquals(ORDER_NUMBER, result.orderNumber());
        assertEquals(new BigDecimal("105.00"), result.totalAmount());
        verify(adminOrderRepository).findByOrderNumber(ORDER_NUMBER);
    }

    @Test
    void findByOrderNumber_missingOrderThrows() {
        when(adminOrderRepository.findByOrderNumber(ORDER_NUMBER))
                .thenReturn(Optional.empty());

        assertThrows(OrderNotFoundException.class,
                () -> service.findByOrderNumber(ORDER_NUMBER));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "  \t  "})
    void findByOrderNumber_rejectsNullOrBlank(String orderNumber) {
        assertThrows(IllegalArgumentException.class,
                () -> service.findByOrderNumber(orderNumber));
        verifyNoInteractions(adminOrderRepository);
    }

    // -------------------- Cancellation validation --------------------

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", " \t "})
    void cancel_rejectsMissingOrderNumber(String orderNumber) {
        assertThrows(IllegalArgumentException.class,
                () -> service.cancel(orderNumber, "Customer request", ACTOR, REQUEST_ID));
        verifyNoInteractions(orderRepository, inventoryRepository,
                promotionRedemptionRepository, auditService);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", " \n "})
    void cancel_rejectsMissingReasonBeforeLocking(String reason) {
        assertThrows(IllegalArgumentException.class,
                () -> service.cancel(ORDER_NUMBER, reason, ACTOR, REQUEST_ID));
        verifyNoInteractions(orderRepository, inventoryRepository,
                promotionRedemptionRepository, auditService);
    }

    @Test
    void cancel_missingOrderThrowsAndDoesNotModifyStock() {
        when(orderRepository.findByOrderNumberForUpdate(ORDER_NUMBER))
                .thenReturn(Optional.empty());

        assertThrows(OrderNotFoundException.class,
                () -> cancel(ORDER_NUMBER, "Customer request"));
        verifyNoInteractions(inventoryRepository, promotionRedemptionRepository, auditService);
    }

    @Test
    void cancel_paidOrderIsRejectedWithoutReleasingReservations() {
        Order order = pendingOrder(null);
        order.markPaid();
        givenOrderForCancellation(order);

        assertThrows(InvalidOrderStateException.class,
                () -> cancel(ORDER_NUMBER, "Customer request"));
        assertEquals(OrderStatus.PAID, order.getStatus());
        verifyNoInteractions(inventoryRepository, promotionRedemptionRepository, auditService);
    }

    @Test
    void cancel_failedPaymentOrderIsRejectedWithoutReleasingReservations() {
        Order order = pendingOrder(null);
        order.markPaymentFailed();
        givenOrderForCancellation(order);

        assertThrows(InvalidOrderStateException.class,
                () -> cancel(ORDER_NUMBER, "Customer request"));
        assertEquals(OrderStatus.PAYMENT_FAILED, order.getStatus());
        verifyNoInteractions(inventoryRepository, promotionRedemptionRepository, auditService);
    }

    @Test
    void cancel_alreadyCancelledOrderIsIdempotent() {
        Order order = pendingOrder(null);
        order.cancel();
        givenOrderForCancellation(order);

        AdminOrderResponse result = cancel(ORDER_NUMBER, "Second request");

        assertEquals("CANCELLED", result.status());
        verify(orderRepository).findByOrderNumberForUpdate(ORDER_NUMBER);
        verifyNoInteractions(inventoryRepository, promotionRedemptionRepository, auditService);
    }

    // -------------------- Successful cancellation --------------------

    @Test
    void cancel_pendingOrderWithoutItemsChangesStateAndWritesAudit() {
        Order order = pendingOrder(null);
        givenOrderForCancellation(order);
        noPromotionReservation();

        AdminOrderResponse result = cancel("  " + ORDER_NUMBER + "  ", "Customer request");

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals("CANCELLED", result.status());
        assertEquals(ORDER_NUMBER, result.orderNumber());
        verify(orderRepository).findByOrderNumberForUpdate(ORDER_NUMBER);
        verifyNoInteractions(inventoryRepository);
        verify(auditService).record(eq(ACTOR), eq("ADMIN_ORDER_CANCELLED"),
                eq("ORDER"), eq(ORDER_ID.toString()),
                contains("releasedInventoryQuantity=0"), eq(REQUEST_ID));
    }

    @Test
    void cancel_releasesReservedQuantityWithoutIncreasingPhysicalStock() {
        Order order = pendingOrder(null);
        order.addItem(item(order, VARIANT_A, "TEE-001", 3, "25.00"));
        Inventory inventory = inventoryWithReservation(10, 3);
        givenOrderForCancellation(order);
        when(inventoryRepository.findByVariantIdForUpdate(VARIANT_A))
                .thenReturn(Optional.of(inventory));
        noPromotionReservation();

        AdminOrderResponse result = cancel(ORDER_NUMBER, "Customer request");

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals(10, inventory.getQuantityOnHand());
        assertEquals(0, inventory.getQuantityReserved());
        assertEquals(10, inventory.getAvailableQuantity());
        assertEquals("CANCELLED", result.status());
        verify(auditService).record(eq(ACTOR), eq("ADMIN_ORDER_CANCELLED"),
                eq("ORDER"), eq(ORDER_ID.toString()),
                contains("releasedInventoryQuantity=3"), eq(REQUEST_ID));
    }

    @Test
    void cancel_aggregatesRepeatedVariantLinesBeforeReleasingStock() {
        Order order = pendingOrder(null);
        order.addItem(item(order, VARIANT_A, "TEE-001", 2, "20.00"));
        order.addItem(item(order, VARIANT_A, "TEE-001", 3, "20.00"));
        Inventory inventory = inventoryWithReservation(15, 5);
        givenOrderForCancellation(order);
        when(inventoryRepository.findByVariantIdForUpdate(VARIANT_A))
                .thenReturn(Optional.of(inventory));
        noPromotionReservation();

        cancel(ORDER_NUMBER, "Customer request");

        assertEquals(0, inventory.getQuantityReserved());
        assertEquals(15, inventory.getQuantityOnHand());
        verify(inventoryRepository, times(1)).findByVariantIdForUpdate(VARIANT_A);
        verify(auditService).record(anyString(), eq("ADMIN_ORDER_CANCELLED"),
                eq("ORDER"), eq(ORDER_ID.toString()),
                contains("releasedInventoryQuantity=5"), anyString());
    }

    @Test
    void cancel_locksInventoriesInDeterministicVariantOrder() {
        Order order = pendingOrder(null);
        // Intentionally reverse order of item insertion.
        order.addItem(item(order, VARIANT_B, "TEE-002", 2, "20.00"));
        order.addItem(item(order, VARIANT_A, "TEE-001", 1, "20.00"));
        Inventory inventoryA = inventoryWithReservation(10, 1);
        Inventory inventoryB = inventoryWithReservation(10, 2);
        givenOrderForCancellation(order);
        when(inventoryRepository.findByVariantIdForUpdate(VARIANT_A))
                .thenReturn(Optional.of(inventoryA));
        when(inventoryRepository.findByVariantIdForUpdate(VARIANT_B))
                .thenReturn(Optional.of(inventoryB));
        noPromotionReservation();

        cancel(ORDER_NUMBER, "Customer request");

        InOrder lockingOrder = inOrder(inventoryRepository);
        lockingOrder.verify(inventoryRepository).findByVariantIdForUpdate(VARIANT_A);
        lockingOrder.verify(inventoryRepository).findByVariantIdForUpdate(VARIANT_B);
        assertEquals(0, inventoryA.getQuantityReserved());
        assertEquals(0, inventoryB.getQuantityReserved());
        verify(auditService).record(anyString(), eq("ADMIN_ORDER_CANCELLED"),
                eq("ORDER"), eq(ORDER_ID.toString()),
                contains("releasedInventoryQuantity=3"), anyString());
    }

    @Test
    void cancel_releasesPromotionReservationAndRecordsPromotionCode() {
        Order order = pendingOrder("SAVE5");
        givenOrderForCancellation(order);
        PromotionRedemption redemption = mock(PromotionRedemption.class);
        when(promotionRedemptionRepository.findByOrderIdForUpdate(ORDER_ID))
                .thenReturn(Optional.of(redemption));

        AdminOrderResponse result = cancel(ORDER_NUMBER, "Customer request");

        assertEquals("CANCELLED", result.status());
        verify(redemption).release();
        verify(auditService).record(eq(ACTOR), eq("ADMIN_ORDER_CANCELLED"),
                eq("ORDER"), eq(ORDER_ID.toString()),
                argThat((String details) -> details.contains("promotionCode=SAVE5")
                        && details.contains("promotionReleased=true")),
                eq(REQUEST_ID));
    }

    @Test
    void cancel_withoutPromotionUsesNoneInAudit() {
        Order order = pendingOrder(null);
        givenOrderForCancellation(order);
        noPromotionReservation();

        cancel(ORDER_NUMBER, "Customer request");

        verify(auditService).record(eq(ACTOR), eq("ADMIN_ORDER_CANCELLED"),
                eq("ORDER"), eq(ORDER_ID.toString()),
                argThat((String details) -> details.contains("promotionCode=NONE")
                        && details.contains("promotionReleased=false")),
                eq(REQUEST_ID));
    }

    @Test
    void cancel_sanitizesLineBreaksInAuditReason() {
        Order order = pendingOrder(null);
        givenOrderForCancellation(order);
        noPromotionReservation();

        cancel(ORDER_NUMBER, "  Customer\nrequest\rconfirmed  ");

        ArgumentCaptor<String> details = ArgumentCaptor.forClass(String.class);
        verify(auditService).record(eq(ACTOR), eq("ADMIN_ORDER_CANCELLED"),
                eq("ORDER"), eq(ORDER_ID.toString()), details.capture(), eq(REQUEST_ID));
        assertTrue(details.getValue().contains("reason=Customer request confirmed"));
        assertFalse(details.getValue().contains("\n"));
        assertFalse(details.getValue().contains("\r"));
    }

    // -------------------- Error handling --------------------

    @Test
    void cancel_missingInventoryFailsBeforeCancellingOrderOrAuditing() {
        Order order = pendingOrder(null);
        order.addItem(item(order, VARIANT_A, "TEE-001", 2, "25.00"));
        givenOrderForCancellation(order);
        when(inventoryRepository.findByVariantIdForUpdate(VARIANT_A))
                .thenReturn(Optional.empty());

        assertThrows(InventoryNotFoundException.class,
                () -> cancel(ORDER_NUMBER, "Customer request"));

        assertEquals(OrderStatus.PENDING_PAYMENT, order.getStatus());
        verifyNoInteractions(promotionRedemptionRepository, auditService);
    }

    @Test
    void cancel_inventoryReleaseFailureDoesNotWriteAuditOrChangeOrderState() {
        Order order = pendingOrder(null);
        order.addItem(item(order, VARIANT_A, "TEE-001", 3, "25.00"));
        // Only 1 unit is reserved, so releasing 3 must fail.
        Inventory inventory = inventoryWithReservation(10, 1);
        givenOrderForCancellation(order);
        when(inventoryRepository.findByVariantIdForUpdate(VARIANT_A))
                .thenReturn(Optional.of(inventory));

        assertThrows(IllegalArgumentException.class,
                () -> cancel(ORDER_NUMBER, "Customer request"));

        assertEquals(OrderStatus.PENDING_PAYMENT, order.getStatus());
        assertEquals(1, inventory.getQuantityReserved());
        verifyNoInteractions(promotionRedemptionRepository, auditService);
    }

    @Test
    void cancel_promotionReleaseFailureDoesNotWriteAuditOrCancelOrder() {
        Order order = pendingOrder("SAVE5");
        givenOrderForCancellation(order);
        PromotionRedemption redemption = mock(PromotionRedemption.class);
        when(promotionRedemptionRepository.findByOrderIdForUpdate(ORDER_ID))
                .thenReturn(Optional.of(redemption));
        doThrow(new IllegalStateException("Cannot release redeemed promotion"))
                .when(redemption).release();

        assertThrows(IllegalStateException.class,
                () -> cancel(ORDER_NUMBER, "Customer request"));

        assertEquals(OrderStatus.PENDING_PAYMENT, order.getStatus());
        verifyNoInteractions(auditService);
    }

    // -------------------- Fixtures --------------------

    private Order pendingOrder(String promotionCode) {
        User user = mock(User.class);
        BigDecimal discount = promotionCode == null
                ? BigDecimal.ZERO : new BigDecimal("5.00");
        Order order = new Order(
                user, ORDER_NUMBER,
                new BigDecimal("100.00"), new BigDecimal("10.00"),
                promotionCode, discount, "ZAR",
                "Ada", "Lovelace", "0123456789",
                "1 Test Street", null, "Pretoria", "Gauteng", "0001",
                "ZA", "admin-order-test-111");
        ReflectionTestUtils.setField(order, "id", ORDER_ID);
        ReflectionTestUtils.setField(order, "createdAt", CREATED_AT);
        return order;
    }

    private OrderItem item(Order order, UUID variantId, String sku,
                           int quantity, String unitPrice) {
        ProductVariant variant = mock(ProductVariant.class);
        lenient().when(variant.getId()).thenReturn(variantId);
        return new OrderItem(order, variant, "Test Shirt", "test-shirt",
                sku, "Black", "M", quantity, new BigDecimal(unitPrice));
    }

    private Inventory inventoryWithReservation(int onHand, int reserved) {
        Inventory inventory = new Inventory(mock(ProductVariant.class), onHand, 1);
        if (reserved > 0) {
            inventory.reserve(reserved);
        }
        return inventory;
    }

    private void givenOrderForCancellation(Order order) {
        when(orderRepository.findByOrderNumberForUpdate(ORDER_NUMBER))
                .thenReturn(Optional.of(order));
    }

    private void noPromotionReservation() {
        when(promotionRedemptionRepository.findByOrderIdForUpdate(ORDER_ID))
                .thenReturn(Optional.empty());
    }

    private AdminOrderResponse cancel(String orderNumber, String reason) {
        return service.cancel(orderNumber, reason, ACTOR, REQUEST_ID);
    }
}
