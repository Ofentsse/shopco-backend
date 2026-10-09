package com.shopco.order.application;

import com.shopco.cart.domain.Cart;
import com.shopco.cart.domain.CartItem;
import com.shopco.cart.repository.CartRepository;
import com.shopco.catalog.domain.Product;
import com.shopco.catalog.domain.ProductVariant;
import com.shopco.inventory.domain.Inventory;
import com.shopco.inventory.repository.InventoryRepository;
import com.shopco.order.api.CheckoutRequest;
import com.shopco.order.domain.Order;
import com.shopco.order.domain.OrderStatus;
import com.shopco.order.repository.OrderRepository;
import com.shopco.promotion.application.AppliedPromotion;
import com.shopco.promotion.application.PromotionCheckoutService;
import com.shopco.promotion.domain.Promotion;
import com.shopco.promotion.domain.PromotionRedemption;
import com.shopco.promotion.domain.PromotionRedemptionStatus;
import com.shopco.promotion.repository.PromotionRedemptionRepository;
import com.shopco.user.domain.User;
import com.shopco.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CheckoutServiceIntegrationTest {

    private static final String EMAIL =
            "customer@example.com";

    private static final String NORMAL_IDEMPOTENCY_KEY =
            "checkout-001";

    private static final String PROMOTION_IDEMPOTENCY_KEY =
            "checkout-promo-001";

    @Mock
    private UserRepository userRepository;

    @Mock
    private CartRepository cartRepository;

    @Mock
    private InventoryRepository inventoryRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private PromotionCheckoutService
            promotionCheckoutService;

    @Mock
    private PromotionRedemptionRepository
            promotionRedemptionRepository;

    @Mock
    private User user;

    @Mock
    private Cart cart;

    @Mock
    private CartItem cartItem;

    @Mock
    private ProductVariant variant;

    @Mock
    private Product product;

    @Mock
    private Promotion promotion;

    private CheckoutService checkoutService;

    private UUID userId;

    private UUID variantId;

    @BeforeEach
    void setUp() {

        userId =
                UUID.randomUUID();

        variantId =
                UUID.randomUUID();

        checkoutService =
                new CheckoutService(
                        userRepository,
                        cartRepository,
                        inventoryRepository,
                        orderRepository,
                        promotionCheckoutService,
                        promotionRedemptionRepository
                );
    }

    /*
     * =========================================================
     * 1. NORMAL CHECKOUT
     * =========================================================
     *
     * Valid cart:
     *
     * - reserves inventory
     * - creates PENDING_PAYMENT order
     * - no promotion
     * - no redemption
     * - clears cart
     * =========================================================
     */

    @Test
    void checkoutShouldCreatePendingOrderReserveInventoryAndClearCart() {

        Inventory inventory =
                prepareSuccessfulCheckout(
                        NORMAL_IDEMPOTENCY_KEY,
                        new BigDecimal("299.99"),
                        2,
                        10
                );

        CheckoutRequest request =
                normalCheckoutRequest();

        var response =
                checkoutService
                        .checkout(
                                EMAIL,
                                NORMAL_IDEMPOTENCY_KEY,
                                request
                        );

        assertNotNull(
                response
        );

        /*
         * ---------------------------------------------------------
         * INVENTORY
         * ---------------------------------------------------------
         *
         * Physical stock remains unchanged until
         * payment succeeds.
         *
         * 10 on hand
         * 2 reserved
         * 8 available
         */

        assertEquals(
                10,
                inventory.getQuantityOnHand()
        );

        assertEquals(
                2,
                inventory.getQuantityReserved()
        );

        assertEquals(
                8,
                inventory.getAvailableQuantity()
        );

        /*
         * ---------------------------------------------------------
         * ORDER
         * ---------------------------------------------------------
         */

        ArgumentCaptor<Order> orderCaptor =
                ArgumentCaptor.forClass(
                        Order.class
                );

        verify(
                orderRepository
        ).save(
                orderCaptor.capture()
        );

        Order savedOrder =
                orderCaptor.getValue();

        assertEquals(
                OrderStatus.PENDING_PAYMENT,
                savedOrder.getStatus()
        );

        assertMoney(
                "599.98",
                savedOrder.getSubtotal()
        );

        assertMoney(
                "0",
                savedOrder.getShippingFee()
        );

        assertNull(
                savedOrder.getPromotionCode()
        );

        assertMoney(
                "0",
                savedOrder.getDiscountAmount()
        );

        assertMoney(
                "599.98",
                savedOrder.getTotalAmount()
        );

        assertEquals(
                "ZAR",
                savedOrder.getCurrency()
        );

        assertEquals(
                1,
                savedOrder.getItems().size()
        );

        /*
         * ---------------------------------------------------------
         * PROMOTION
         * ---------------------------------------------------------
         */

        verify(
                promotionCheckoutService
        ).apply(
                null,
                userId,
                new BigDecimal("599.98")
        );

        /*
         * Normal checkout must not create a
         * promotion redemption.
         */
        verifyNoInteractions(
                promotionRedemptionRepository
        );

        /*
         * ---------------------------------------------------------
         * CART
         * ---------------------------------------------------------
         */

        verify(
                cart
        ).clear();
    }

    /*
     * =========================================================
     * 2. IDEMPOTENT CHECKOUT
     * =========================================================
     *
     * Same user + same Idempotency-Key:
     *
     * return original order
     *
     * Do not:
     *
     * - reopen cart
     * - reserve inventory
     * - reapply promotion
     * - create redemption
     * - create another order
     * =========================================================
     */

    @Test
    void checkoutShouldReturnExistingOrderForRepeatedIdempotencyKey() {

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

        Order existingOrder =
                new Order(
                        user,
                        "SCO-EXISTING-001",
                        new BigDecimal("599.98"),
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
                        NORMAL_IDEMPOTENCY_KEY
                );

        when(
                orderRepository
                        .findByUserIdAndIdempotencyKey(
                                userId,
                                NORMAL_IDEMPOTENCY_KEY
                        )
        ).thenReturn(
                Optional.of(
                        existingOrder
                )
        );

        var response =
                checkoutService
                        .checkout(
                                EMAIL,
                                NORMAL_IDEMPOTENCY_KEY,
                                normalCheckoutRequest()
                        );

        assertNotNull(
                response
        );

        assertEquals(
                "SCO-EXISTING-001",
                response.orderNumber()
        );

        /*
         * Existing order must be returned before
         * any commerce side effects occur.
         */
        verifyNoInteractions(
                cartRepository
        );

        verifyNoInteractions(
                inventoryRepository
        );

        verifyNoInteractions(
                promotionCheckoutService
        );

        verifyNoInteractions(
                promotionRedemptionRepository
        );

        verify(
                orderRepository,
                never()
        ).save(
                any(Order.class)
        );
    }

    /*
     * =========================================================
     * 3. PROMOTIONAL CHECKOUT
     * =========================================================
     *
     * Promotion submitted:
     *
     * subtotal       = R600.00
     * discount       = R90.00
     * shipping       = R0.00
     *
     * total          = R510.00
     *
     * Redemption:
     *
     * RESERVED
     * =========================================================
     */

    @Test
    void checkoutShouldApplyPromotionStoreDiscountAndReserveRedemption() {

        Inventory inventory =
                prepareSuccessfulCheckout(
                        PROMOTION_IDEMPOTENCY_KEY,
                        new BigDecimal("300.00"),
                        2,
                        10
                );

        /*
         * The checkout service uses the canonical
         * promotion code from the locked promotion.
         */
        when(
                promotion.getCode()
        ).thenReturn(
                "SAVE15"
        );

        /*
         * PromotionRedemption snapshots the
         * promotion discount value.
         */
        when(
                promotion.getDiscountValue()
        ).thenReturn(
                new BigDecimal("15.00")
        );

        AppliedPromotion appliedPromotion =
                new AppliedPromotion(
                        promotion,
                        new BigDecimal("90.00")
                );

        when(
                promotionCheckoutService
                        .apply(
                                " save15 ",
                                userId,
                                new BigDecimal("600.00")
                        )
        ).thenReturn(
                appliedPromotion
        );

        CheckoutRequest request =
                promotionalCheckoutRequest();

        var response =
                checkoutService
                        .checkout(
                                EMAIL,
                                PROMOTION_IDEMPOTENCY_KEY,
                                request
                        );

        assertNotNull(
                response
        );

        /*
         * ---------------------------------------------------------
         * INVENTORY
         * ---------------------------------------------------------
         *
         * Stock is reserved, not consumed.
         */

        assertEquals(
                10,
                inventory.getQuantityOnHand()
        );

        assertEquals(
                2,
                inventory.getQuantityReserved()
        );

        assertEquals(
                8,
                inventory.getAvailableQuantity()
        );

        /*
         * ---------------------------------------------------------
         * ORDER
         * ---------------------------------------------------------
         */

        ArgumentCaptor<Order> orderCaptor =
                ArgumentCaptor.forClass(
                        Order.class
                );

        verify(
                orderRepository
        ).save(
                orderCaptor.capture()
        );

        Order savedOrder =
                orderCaptor.getValue();

        assertEquals(
                OrderStatus.PENDING_PAYMENT,
                savedOrder.getStatus()
        );

        assertEquals(
                "SAVE15",
                savedOrder.getPromotionCode()
        );

        assertMoney(
                "600.00",
                savedOrder.getSubtotal()
        );

        assertMoney(
                "0",
                savedOrder.getShippingFee()
        );

        assertMoney(
                "90.00",
                savedOrder.getDiscountAmount()
        );

        /*
         * total =
         *
         * 600.00
         * - 90.00
         * + 0.00
         *
         * = 510.00
         */
        assertMoney(
                "510.00",
                savedOrder.getTotalAmount()
        );

        assertEquals(
                "ZAR",
                savedOrder.getCurrency()
        );

        /*
         * ---------------------------------------------------------
         * RESPONSE
         * ---------------------------------------------------------
         */

        assertEquals(
                "SAVE15",
                response.promotionCode()
        );

        assertMoney(
                "90.00",
                response.discountAmount()
        );

        assertMoney(
                "510.00",
                response.totalAmount()
        );

        /*
         * ---------------------------------------------------------
         * PROMOTION SERVICE
         * ---------------------------------------------------------
         */

        verify(
                promotionCheckoutService
        ).apply(
                " save15 ",
                userId,
                new BigDecimal("600.00")
        );

        /*
         * ---------------------------------------------------------
         * PROMOTION REDEMPTION
         * ---------------------------------------------------------
         */

        ArgumentCaptor<PromotionRedemption>
                redemptionCaptor =
                ArgumentCaptor.forClass(
                        PromotionRedemption.class
                );

        verify(
                promotionRedemptionRepository
        ).save(
                redemptionCaptor.capture()
        );

        PromotionRedemption redemption =
                redemptionCaptor.getValue();

        assertSame(
                promotion,
                redemption.getPromotion()
        );

        assertSame(
                savedOrder,
                redemption.getOrder()
        );

        assertSame(
                user,
                redemption.getUser()
        );

        assertEquals(
                "SAVE15",
                redemption.getPromotionCode()
        );

        assertMoney(
                "15.00",
                redemption.getDiscountValue()
        );

        assertMoney(
                "90.00",
                redemption.getDiscountAmount()
        );

        assertEquals(
                PromotionRedemptionStatus.RESERVED,
                redemption.getStatus()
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

        /*
         * ---------------------------------------------------------
         * CART
         * ---------------------------------------------------------
         */

        verify(
                cart
        ).clear();
    }

    /*
     * =========================================================
     * HELPERS
     * =========================================================
     */

    private Inventory prepareSuccessfulCheckout(
            String idempotencyKey,
            BigDecimal unitPrice,
            int quantity,
            int quantityOnHand
    ) {

        /*
         * ---------------------------------------------------------
         * USER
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

        /*
         * ---------------------------------------------------------
         * NEW CHECKOUT
         * ---------------------------------------------------------
         */

        when(
                orderRepository
                        .findByUserIdAndIdempotencyKey(
                                userId,
                                idempotencyKey
                        )
        ).thenReturn(
                Optional.empty()
        );

        /*
         * ---------------------------------------------------------
         * CART
         * ---------------------------------------------------------
         */

        when(
                cartRepository
                        .findByUserId(
                                userId
                        )
        ).thenReturn(
                Optional.of(
                        cart
                )
        );

        when(
                cart.getItems()
        ).thenReturn(
                List.of(
                        cartItem
                )
        );

        when(
                cartItem.getVariant()
        ).thenReturn(
                variant
        );

        when(
                cartItem.getQuantity()
        ).thenReturn(
                quantity
        );

        /*
         * ---------------------------------------------------------
         * VARIANT
         * ---------------------------------------------------------
         */

        when(
                variant.getId()
        ).thenReturn(
                variantId
        );

        when(
                variant.getProduct()
        ).thenReturn(
                product
        );

        when(
                variant.isActive()
        ).thenReturn(
                true
        );

        when(
                variant.getPrice()
        ).thenReturn(
                unitPrice
        );

        when(
                variant.getSku()
        ).thenReturn(
                "SKU-001"
        );

        when(
                variant.getColour()
        ).thenReturn(
                "Black"
        );

        when(
                variant.getSize()
        ).thenReturn(
                "M"
        );

        /*
         * ---------------------------------------------------------
         * PRODUCT
         * ---------------------------------------------------------
         */

        when(
                product.isActive()
        ).thenReturn(
                true
        );

        when(
                product.getName()
        ).thenReturn(
                "Test Product"
        );

        when(
                product.getSlug()
        ).thenReturn(
                "test-product"
        );

        /*
         * ---------------------------------------------------------
         * INVENTORY
         * ---------------------------------------------------------
         */

        Inventory inventory =
                new Inventory(
                        variant,
                        quantityOnHand,
                        2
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

        /*
         * ---------------------------------------------------------
         * ORDER SAVE
         * ---------------------------------------------------------
         *
         * Return the same order object supplied
         * to the repository.
         */
        when(
                orderRepository
                        .save(
                                any(Order.class)
                        )
        ).thenAnswer(
                invocation ->
                        invocation.getArgument(
                                0
                        )
        );

        return inventory;
    }

    private CheckoutRequest normalCheckoutRequest() {

        return new CheckoutRequest(
                "Archibold",
                "Kganyago",
                "0712345678",
                "10 Main Street",
                null,
                "Pretoria",
                "Gauteng",
                "0002",
                "ZA"
        );
    }

    private CheckoutRequest promotionalCheckoutRequest() {

        return new CheckoutRequest(
                "Archibold",
                "Kganyago",
                "0712345678",
                "10 Main Street",
                null,
                "Pretoria",
                "Gauteng",
                "0002",
                "ZA",
                " save15 "
        );
    }

    private void assertMoney(
            String expected,
            BigDecimal actual
    ) {

        assertEquals(
                0,
                new BigDecimal(
                        expected
                ).compareTo(
                        actual
                )
        );
    }
}