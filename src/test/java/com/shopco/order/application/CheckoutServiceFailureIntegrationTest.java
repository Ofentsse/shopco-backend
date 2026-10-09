package com.shopco.order.application;

import com.shopco.cart.domain.Cart;
import com.shopco.cart.domain.CartItem;
import com.shopco.cart.repository.CartRepository;
import com.shopco.catalog.domain.Product;
import com.shopco.catalog.domain.ProductVariant;
import com.shopco.inventory.domain.Inventory;
import com.shopco.inventory.repository.InventoryRepository;
import com.shopco.order.api.CheckoutRequest;
import com.shopco.order.repository.OrderRepository;
import com.shopco.promotion.application.PromotionCheckoutService;
import com.shopco.promotion.repository.PromotionRedemptionRepository;
import com.shopco.shared.exception.EmptyCartException;
import com.shopco.shared.exception.InsufficientStockException;
import com.shopco.user.domain.User;
import com.shopco.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CheckoutServiceFailureIntegrationTest {

    private static final String EMAIL =
            "customer@example.com";

    private static final String IDEMPOTENCY_KEY =
            "checkout-failure-001";

    @Mock
    private UserRepository userRepository;

    @Mock
    private CartRepository cartRepository;

    @Mock
    private InventoryRepository inventoryRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private PromotionCheckoutService promotionCheckoutService;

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
     * CART DOES NOT EXIST
     * =========================================================
     */

    @Test
    void checkoutShouldRejectWhenCartDoesNotExist() {

        stubAuthenticatedUserAndNewCheckout();

        when(
                cartRepository
                        .findByUserId(
                                userId
                        )
        ).thenReturn(
                Optional.empty()
        );

        assertThrows(
                EmptyCartException.class,
                () ->
                        checkoutService.checkout(
                                EMAIL,
                                IDEMPOTENCY_KEY,
                                checkoutRequest()
                        )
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
    }

    /*
     * =========================================================
     * CART EXISTS BUT IS EMPTY
     * =========================================================
     */

    @Test
    void checkoutShouldRejectEmptyCart() {

        stubAuthenticatedUserAndNewCheckout();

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
                List.of()
        );

        assertThrows(
                EmptyCartException.class,
                () ->
                        checkoutService.checkout(
                                EMAIL,
                                IDEMPOTENCY_KEY,
                                checkoutRequest()
                        )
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
    }

    /*
     * =========================================================
     * INVENTORY RECORD MISSING
     * =========================================================
     */

    @Test
    void checkoutShouldRejectWhenInventoryRecordIsMissing() {

        stubAuthenticatedUserAndNewCheckout();

        stubActiveCartLine(
                2
        );

        when(
                inventoryRepository
                        .findByVariantIdForUpdate(
                                variantId
                        )
        ).thenReturn(
                Optional.empty()
        );

        assertThrows(
                InsufficientStockException.class,
                () ->
                        checkoutService.checkout(
                                EMAIL,
                                IDEMPOTENCY_KEY,
                                checkoutRequest()
                        )
        );

        /*
         * Promotion processing is never reached.
         */
        verifyNoInteractions(
                promotionCheckoutService
        );

        verifyNoInteractions(
                promotionRedemptionRepository
        );
    }

    /*
     * =========================================================
     * INSUFFICIENT AVAILABLE STOCK
     * =========================================================
     */

    @Test
    void checkoutShouldRejectWhenRequestedQuantityExceedsAvailableStock() {

        stubAuthenticatedUserAndNewCheckout();

        stubActiveCartLine(
                2
        );

        Inventory inventory =
                new Inventory(
                        variant,
                        1,
                        0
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

        assertThrows(
                InsufficientStockException.class,
                () ->
                        checkoutService.checkout(
                                EMAIL,
                                IDEMPOTENCY_KEY,
                                checkoutRequest()
                        )
        );

        /*
         * Reservation never occurs.
         */
        assertEquals(
                1,
                inventory.getQuantityOnHand()
        );

        assertEquals(
                0,
                inventory.getQuantityReserved()
        );

        assertEquals(
                1,
                inventory.getAvailableQuantity()
        );

        verifyNoInteractions(
                promotionCheckoutService
        );

        verifyNoInteractions(
                promotionRedemptionRepository
        );
    }

    /*
     * =========================================================
     * INACTIVE PRODUCT VARIANT
     * =========================================================
     */

    @Test
    void checkoutShouldRejectInactiveVariant() {

        stubAuthenticatedUserAndNewCheckout();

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
                variant.getProduct()
        ).thenReturn(
                product
        );

        /*
         * False is the default boolean value,
         * therefore no unnecessary stub is needed
         * for variant.isActive().
         */
        assertThrows(
                IllegalStateException.class,
                () ->
                        checkoutService.checkout(
                                EMAIL,
                                IDEMPOTENCY_KEY,
                                checkoutRequest()
                        )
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
    }

    /*
     * =========================================================
     * HELPERS
     * =========================================================
     */

    private void stubAuthenticatedUserAndNewCheckout() {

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
                        .findByUserIdAndIdempotencyKey(
                                userId,
                                IDEMPOTENCY_KEY
                        )
        ).thenReturn(
                Optional.empty()
        );
    }

    private void stubActiveCartLine(
            int quantity
    ) {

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
                variant.getSku()
        ).thenReturn(
                "SKU-001"
        );
    }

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