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
import com.shopco.order.repository.OrderRepository;
import com.shopco.promotion.application.PromotionCheckoutService;
import com.shopco.promotion.repository.PromotionRedemptionRepository;
import com.shopco.shared.exception.InsufficientStockException;
import com.shopco.user.domain.User;
import com.shopco.user.repository.UserRepository;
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
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CheckoutInventoryRaceContractTest {

    private static final String EMAIL_A =
            "customer-a@example.com";

    private static final String EMAIL_B =
            "customer-b@example.com";

    private static final String IDEMPOTENCY_A =
            "race-checkout-a";

    private static final String IDEMPOTENCY_B =
            "race-checkout-b";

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

    private CheckoutService checkoutService;

    @BeforeEach
    void setUp() {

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
     * RACE CONTRACT 1
     *
     * Two customers want the same stock.
     *
     * Physical stock = 5
     *
     * Customer A requests 3.
     * Customer B requests 3.
     *
     * Once A's inventory transaction wins:
     *
     * available = 2
     *
     * B must fail rather than overselling.
     * =========================================================
     */

    @Test
    void secondSerializedCheckoutShouldFailInsteadOfOversellingInventory() {

        UUID userAId =
                UUID.randomUUID();

        UUID userBId =
                UUID.randomUUID();

        UUID variantId =
                UUID.randomUUID();

        User userA =
                mock(User.class);

        User userB =
                mock(User.class);

        Cart cartA =
                mock(Cart.class);

        Cart cartB =
                mock(Cart.class);

        CartItem itemA =
                mock(CartItem.class);

        CartItem itemB =
                mock(CartItem.class);

        ProductVariant variant =
                mock(ProductVariant.class);

        Product product =
                mock(Product.class);

        /*
         * ---------------------------------------------------------
         * USERS
         * ---------------------------------------------------------
         */

        when(
                userA.getId()
        ).thenReturn(
                userAId
        );

        when(
                userB.getId()
        ).thenReturn(
                userBId
        );

        when(
                userRepository
                        .findByEmailIgnoreCase(
                                EMAIL_A
                        )
        ).thenReturn(
                Optional.of(
                        userA
                )
        );

        when(
                userRepository
                        .findByEmailIgnoreCase(
                                EMAIL_B
                        )
        ).thenReturn(
                Optional.of(
                        userB
                )
        );

        /*
         * Both are new checkout attempts.
         */
        when(
                orderRepository
                        .findByUserIdAndIdempotencyKey(
                                userAId,
                                IDEMPOTENCY_A
                        )
        ).thenReturn(
                Optional.empty()
        );

        when(
                orderRepository
                        .findByUserIdAndIdempotencyKey(
                                userBId,
                                IDEMPOTENCY_B
                        )
        ).thenReturn(
                Optional.empty()
        );

        /*
         * ---------------------------------------------------------
         * CARTS
         * ---------------------------------------------------------
         */

        when(
                cartRepository
                        .findByUserId(
                                userAId
                        )
        ).thenReturn(
                Optional.of(
                        cartA
                )
        );

        when(
                cartRepository
                        .findByUserId(
                                userBId
                        )
        ).thenReturn(
                Optional.of(
                        cartB
                )
        );

        when(
                cartA.getItems()
        ).thenReturn(
                List.of(
                        itemA
                )
        );

        when(
                cartB.getItems()
        ).thenReturn(
                List.of(
                        itemB
                )
        );

        when(
                itemA.getVariant()
        ).thenReturn(
                variant
        );

        when(
                itemB.getVariant()
        ).thenReturn(
                variant
        );

        /*
         * Each customer wants 3 units.
         */
        when(
                itemA.getQuantity()
        ).thenReturn(
                3
        );

        when(
                itemB.getQuantity()
        ).thenReturn(
                3
        );

        /*
         * ---------------------------------------------------------
         * PRODUCT + VARIANT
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
                product.isActive()
        ).thenReturn(
                true
        );

        when(
                variant.getPrice()
        ).thenReturn(
                new BigDecimal("100.00")
        );

        when(
                variant.getSku()
        ).thenReturn(
                "SKU-RACE-001"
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

        when(
                product.getName()
        ).thenReturn(
                "Race Product"
        );

        when(
                product.getSlug()
        ).thenReturn(
                "race-product"
        );

        /*
         * ---------------------------------------------------------
         * SHARED INVENTORY
         * ---------------------------------------------------------
         *
         * Both requests ultimately operate against
         * the same persisted inventory row.
         *
         * Physical stock:
         *
         * 5
         */
        Inventory inventory =
                new Inventory(
                        variant,
                        5,
                        1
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
         * Return the real order supplied by the
         * service.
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

        /*
         * =========================================================
         * CUSTOMER A WINS
         * =========================================================
         */

        var firstResponse =
                checkoutService
                        .checkout(
                                EMAIL_A,
                                IDEMPOTENCY_A,
                                checkoutRequest()
                        );

        assertNotNull(
                firstResponse
        );

        /*
         * A reserved 3 out of 5.
         */
        assertEquals(
                5,
                inventory.getQuantityOnHand()
        );

        assertEquals(
                3,
                inventory.getQuantityReserved()
        );

        assertEquals(
                2,
                inventory.getAvailableQuantity()
        );

        /*
         * =========================================================
         * CUSTOMER B CONTINUES AFTER THE LOCK
         * =========================================================
         *
         * B sees available = 2.
         *
         * B requested 3.
         *
         * Checkout must fail.
         */

        assertThrows(
                InsufficientStockException.class,
                () ->
                        checkoutService
                                .checkout(
                                        EMAIL_B,
                                        IDEMPOTENCY_B,
                                        checkoutRequest()
                                )
        );

        /*
         * ---------------------------------------------------------
         * FINAL INVENTORY
         * ---------------------------------------------------------
         *
         * Crucial invariant:
         *
         * reserved stock never exceeds
         * physical stock.
         */

        assertEquals(
                5,
                inventory.getQuantityOnHand()
        );

        assertEquals(
                3,
                inventory.getQuantityReserved()
        );

        assertEquals(
                2,
                inventory.getAvailableQuantity()
        );

        /*
         * Only the winning checkout created
         * an order.
         */
        verify(
                orderRepository,
                times(1)
        ).save(
                any(Order.class)
        );

        /*
         * Winner clears its cart.
         */
        verify(
                cartA
        ).clear();

        /*
         * Losing checkout must not clear the cart.
         */
        verify(
                cartB,
                never()
        ).clear();

        /*
         * Promotion processing is reached only
         * by the successful checkout.
         */
        verify(
                promotionCheckoutService,
                times(1)
        ).apply(
                null,
                userAId,
                new BigDecimal("300.00")
        );

        verifyNoInteractions(
                promotionRedemptionRepository
        );
    }

    /*
     * =========================================================
     * RACE CONTRACT 2
     *
     * Multiple overlapping variants must always
     * be locked in deterministic UUID order.
     *
     * This reduces classic deadlock situations:
     *
     * Transaction A:
     * Variant 1 -> Variant 2
     *
     * Transaction B:
     * Variant 2 -> Variant 1
     *
     * Checkout forces both to:
     *
     * Variant 1 -> Variant 2
     * =========================================================
     */

    @Test
    void checkoutShouldAcquireInventoryLocksInDeterministicVariantOrder() {

        UUID userId =
                UUID.randomUUID();

        UUID lowVariantId =
                UUID.fromString(
                        "00000000-0000-0000-0000-000000000001"
                );

        UUID highVariantId =
                UUID.fromString(
                        "00000000-0000-0000-0000-000000000002"
                );

        User user =
                mock(User.class);

        Cart cart =
                mock(Cart.class);

        /*
         * Deliberately place the HIGH variant
         * first in the original cart.
         */
        CartItem highItem =
                mock(CartItem.class);

        CartItem lowItem =
                mock(CartItem.class);

        ProductVariant lowVariant =
                mock(ProductVariant.class);

        ProductVariant highVariant =
                mock(ProductVariant.class);

        Product lowProduct =
                mock(Product.class);

        Product highProduct =
                mock(Product.class);

        when(
                user.getId()
        ).thenReturn(
                userId
        );

        when(
                userRepository
                        .findByEmailIgnoreCase(
                                EMAIL_A
                        )
        ).thenReturn(
                Optional.of(
                        user
                )
        );

        when(
                orderRepository
                        .findByUserIdAndIdempotencyKey(
                                userId,
                                IDEMPOTENCY_A
                        )
        ).thenReturn(
                Optional.empty()
        );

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

        /*
         * Original order:
         *
         * HIGH
         * LOW
         */
        when(
                cart.getItems()
        ).thenReturn(
                List.of(
                        highItem,
                        lowItem
                )
        );

        when(
                highItem.getVariant()
        ).thenReturn(
                highVariant
        );

        when(
                lowItem.getVariant()
        ).thenReturn(
                lowVariant
        );

        when(
                highItem.getQuantity()
        ).thenReturn(
                1
        );

        when(
                lowItem.getQuantity()
        ).thenReturn(
                1
        );

        /*
         * ---------------------------------------------------------
         * LOW VARIANT
         * ---------------------------------------------------------
         */

        when(
                lowVariant.getId()
        ).thenReturn(
                lowVariantId
        );

        when(
                lowVariant.getProduct()
        ).thenReturn(
                lowProduct
        );

        when(
                lowVariant.isActive()
        ).thenReturn(
                true
        );

        when(
                lowVariant.getPrice()
        ).thenReturn(
                new BigDecimal("100.00")
        );

        when(
                lowVariant.getSku()
        ).thenReturn(
                "SKU-LOW"
        );

        when(
                lowVariant.getColour()
        ).thenReturn(
                "Black"
        );

        when(
                lowVariant.getSize()
        ).thenReturn(
                "M"
        );

        when(
                lowProduct.isActive()
        ).thenReturn(
                true
        );

        when(
                lowProduct.getName()
        ).thenReturn(
                "Low Variant Product"
        );

        when(
                lowProduct.getSlug()
        ).thenReturn(
                "low-variant-product"
        );

        /*
         * ---------------------------------------------------------
         * HIGH VARIANT
         * ---------------------------------------------------------
         */

        when(
                highVariant.getId()
        ).thenReturn(
                highVariantId
        );

        when(
                highVariant.getProduct()
        ).thenReturn(
                highProduct
        );

        when(
                highVariant.isActive()
        ).thenReturn(
                true
        );

        when(
                highVariant.getPrice()
        ).thenReturn(
                new BigDecimal("200.00")
        );

        when(
                highVariant.getSku()
        ).thenReturn(
                "SKU-HIGH"
        );

        when(
                highVariant.getColour()
        ).thenReturn(
                "White"
        );

        when(
                highVariant.getSize()
        ).thenReturn(
                "L"
        );

        when(
                highProduct.isActive()
        ).thenReturn(
                true
        );

        when(
                highProduct.getName()
        ).thenReturn(
                "High Variant Product"
        );

        when(
                highProduct.getSlug()
        ).thenReturn(
                "high-variant-product"
        );

        Inventory lowInventory =
                new Inventory(
                        lowVariant,
                        10,
                        2
                );

        Inventory highInventory =
                new Inventory(
                        highVariant,
                        10,
                        2
                );

        when(
                inventoryRepository
                        .findByVariantIdForUpdate(
                                lowVariantId
                        )
        ).thenReturn(
                Optional.of(
                        lowInventory
                )
        );

        when(
                inventoryRepository
                        .findByVariantIdForUpdate(
                                highVariantId
                        )
        ).thenReturn(
                Optional.of(
                        highInventory
                )
        );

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

        checkoutService
                .checkout(
                        EMAIL_A,
                        IDEMPOTENCY_A,
                        checkoutRequest()
                );

        /*
         * Although the cart was:
         *
         * HIGH -> LOW
         *
         * inventory locks must be:
         *
         * LOW -> HIGH
         */
        InOrder inventoryLockOrder =
                inOrder(
                        inventoryRepository
                );

        inventoryLockOrder
                .verify(
                        inventoryRepository
                )
                .findByVariantIdForUpdate(
                        lowVariantId
                );

        inventoryLockOrder
                .verify(
                        inventoryRepository
                )
                .findByVariantIdForUpdate(
                        highVariantId
                );

        /*
         * Both reservations succeed.
         */
        assertEquals(
                1,
                lowInventory.getQuantityReserved()
        );

        assertEquals(
                1,
                highInventory.getQuantityReserved()
        );

        assertEquals(
                9,
                lowInventory.getAvailableQuantity()
        );

        assertEquals(
                9,
                highInventory.getAvailableQuantity()
        );

        verify(
                cart
        ).clear();
    }

    /*
     * =========================================================
     * RACE CONTRACT 3
     *
     * IDEMPOTENCY WINNER / LOSER
     *
     * Request A creates the order.
     *
     * A retry arrives after the winner has
     * committed.
     *
     * The retry must discover the existing order
     * before touching:
     *
     * - cart
     * - inventory
     * - promotion
     * - order creation
     * =========================================================
     */

    @Test
    void idempotencyRetryAfterWinnerCommitsShouldNotReserveInventoryTwice() {

        UUID userId =
                UUID.randomUUID();

        UUID variantId =
                UUID.randomUUID();

        User user =
                mock(User.class);

        Cart cart =
                mock(Cart.class);

        CartItem cartItem =
                mock(CartItem.class);

        ProductVariant variant =
                mock(ProductVariant.class);

        Product product =
                mock(Product.class);

        when(
                user.getId()
        ).thenReturn(
                userId
        );

        when(
                userRepository
                        .findByEmailIgnoreCase(
                                EMAIL_A
                        )
        ).thenReturn(
                Optional.of(
                        user
                )
        );

        AtomicReference<Order> savedOrder =
                new AtomicReference<>();

        AtomicInteger lookupNumber =
                new AtomicInteger();

        /*
         * First request:
         *
         * no existing order.
         *
         * Second request:
         *
         * winner's order now exists.
         */
        when(
                orderRepository
                        .findByUserIdAndIdempotencyKey(
                                userId,
                                IDEMPOTENCY_A
                        )
        ).thenAnswer(
                invocation -> {

                    if (lookupNumber
                            .getAndIncrement() == 0) {

                        return Optional.empty();
                    }

                    return Optional.of(
                            savedOrder.get()
                    );
                }
        );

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
                2
        );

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
                product.isActive()
        ).thenReturn(
                true
        );

        when(
                variant.getPrice()
        ).thenReturn(
                new BigDecimal("250.00")
        );

        when(
                variant.getSku()
        ).thenReturn(
                "SKU-IDEMPOTENCY"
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

        when(
                product.getName()
        ).thenReturn(
                "Idempotency Product"
        );

        when(
                product.getSlug()
        ).thenReturn(
                "idempotency-product"
        );

        Inventory inventory =
                new Inventory(
                        variant,
                        10,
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

        when(
                orderRepository
                        .save(
                                any(Order.class)
                        )
        ).thenAnswer(
                invocation -> {

                    Order order =
                            invocation.getArgument(
                                    0
                            );

                    savedOrder.set(
                            order
                    );

                    return order;
                }
        );

        /*
         * =========================================================
         * WINNER
         * =========================================================
         */

        var winner =
                checkoutService
                        .checkout(
                                EMAIL_A,
                                IDEMPOTENCY_A,
                                checkoutRequest()
                        );

        assertNotNull(
                winner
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
         * =========================================================
         * RETRY / LOSER
         * =========================================================
         */

        var retry =
                checkoutService
                        .checkout(
                                EMAIL_A,
                                IDEMPOTENCY_A,
                                checkoutRequest()
                        );

        assertNotNull(
                retry
        );

        assertEquals(
                winner.orderNumber(),
                retry.orderNumber()
        );

        /*
         * Critical invariant:
         *
         * inventory reservation remains 2,
         * not 4.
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
         * Inventory was locked only by the
         * winning request.
         */
        verify(
                inventoryRepository,
                times(1)
        ).findByVariantIdForUpdate(
                variantId
        );

        /*
         * Only one order was created.
         */
        verify(
                orderRepository,
                times(1)
        ).save(
                any(Order.class)
        );

        /*
         * Cart was loaded and cleared only by
         * the winning request.
         */
        verify(
                cartRepository,
                times(1)
        ).findByUserId(
                userId
        );

        verify(
                cart,
                times(1)
        ).clear();

        /*
         * Promotion processing is also performed
         * only once.
         */
        verify(
                promotionCheckoutService,
                times(1)
        ).apply(
                null,
                userId,
                new BigDecimal("500.00")
        );

        verifyNoInteractions(
                promotionRedemptionRepository
        );
    }

    /*
     * =========================================================
     * HELPERS
     * =========================================================
     */

    private CheckoutRequest checkoutRequest() {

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
}