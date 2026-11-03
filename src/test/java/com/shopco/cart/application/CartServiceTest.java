package com.shopco.cart.application;

import com.shopco.cart.api.AddCartItemRequest;
import com.shopco.cart.api.CartResponse;
import com.shopco.cart.api.UpdateCartItemRequest;
import com.shopco.cart.domain.Cart;
import com.shopco.cart.domain.CartItem;
import com.shopco.cart.repository.CartItemRepository;
import com.shopco.cart.repository.CartRepository;
import com.shopco.catalog.domain.Product;
import com.shopco.catalog.domain.ProductVariant;
import com.shopco.catalog.repository.ProductVariantRepository;
import com.shopco.inventory.domain.Inventory;
import com.shopco.inventory.repository.InventoryRepository;
import com.shopco.shared.exception.CartItemNotFoundException;
import com.shopco.shared.exception.InsufficientStockException;
import com.shopco.shared.exception.ProductVariantNotFoundException;
import com.shopco.user.domain.User;
import com.shopco.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for cart business rules. No Spring context, database, or Docker required.
 *
 * Cart/CartItem entities have database-assigned IDs. A null cart ID in these
 * tests is intentional: the service is exercised before persistence, with
 * repositories mocked at its boundary.
 */
@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    private static final String EMAIL = "customer@example.com";
    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID VARIANT_ID = UUID.randomUUID();
    private static final UUID ITEM_ID = UUID.randomUUID();

    @Mock private CartRepository cartRepository;
    @Mock private CartItemRepository cartItemRepository;
    @Mock private ProductVariantRepository productVariantRepository;
    @Mock private InventoryRepository inventoryRepository;
    @Mock private UserRepository userRepository;
    @Mock private User user;

    private CartService service;

    @BeforeEach
    void setUp() {
        service = new CartService(
                cartRepository,
                cartItemRepository,
                productVariantRepository,
                inventoryRepository,
                userRepository);
    }

    @Test
    void getCart_whenNoCartExists_returnsEmptyZarCart() {
        authenticate();
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());

        CartResponse response = service.getCart(EMAIL);

        assertNull(response.cartId());
        assertTrue(response.items().isEmpty());
        assertEquals(0, response.totalItems());
        assertEquals(0, response.subtotal().compareTo(BigDecimal.ZERO));
        assertEquals("ZAR", response.currency());
    }

    @Test
    void getCart_whenUserNoLongerExists_throws() {
        when(userRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.empty());

        assertThrows(IllegalStateException.class, () -> service.getCart(EMAIL));
        verifyNoInteractions(cartRepository);
    }

    @Test
    void getCart_existingCartWithItem_calculatesSubtotalAndUsesBasePriceFallback() {
        Cart cart = existingCart();
        ProductVariant variant = mock(ProductVariant.class);
        Product product = mock(Product.class);
        when(variant.getId()).thenReturn(VARIANT_ID);
        when(variant.getProduct()).thenReturn(product);
        when(product.getBasePrice()).thenReturn(new BigDecimal("149.50"));
        when(product.getImages()).thenReturn(List.of());
        when(inventoryRepository.findByVariantId(VARIANT_ID)).thenReturn(Optional.empty());
        cart.addItem(new CartItem(cart, variant, 2));

        CartResponse response = service.getCart(EMAIL);

        assertEquals(1, response.items().size());
        assertEquals(2, response.totalItems());
        assertEquals(new BigDecimal("299.00"), response.subtotal());
        assertEquals(new BigDecimal("149.50"), response.items().get(0).unitPrice());
        assertEquals(0, response.items().get(0).availableStock());
    }

    @Test
    void addItem_newCart_addsItemAndCalculatesTotals() {
        authenticate();
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());
        when(cartRepository.save(any(Cart.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        ProductVariant variant = activeVariant();
        stock(variant, 10);
        displayPrice(variant, "75.00");

        CartResponse response = service.addItem(EMAIL, new AddCartItemRequest(VARIANT_ID, 3));

        assertEquals(1, response.items().size());
        assertEquals(3, response.totalItems());
        assertEquals(new BigDecimal("225.00"), response.subtotal());
        verify(cartRepository, times(2)).save(any(Cart.class));
    }

    @Test
    void addItem_existingVariant_incrementsQuantity() {
        Cart cart = existingCart();
        ProductVariant variant = activeVariant();
        CartItem item = new CartItem(cart, variant, 2);
        cart.addItem(item);
        when(cartItemRepository.findByCartIdAndVariantId(null, VARIANT_ID))
                .thenReturn(Optional.of(item));
        stock(variant, 10);
        displayPrice(variant, "20.00");

        CartResponse response = service.addItem(EMAIL, new AddCartItemRequest(VARIANT_ID, 3));

        assertEquals(5, item.getQuantity());
        assertEquals(5, response.totalItems());
        assertEquals(new BigDecimal("100.00"), response.subtotal());
        verify(cartRepository).save(cart);
    }

    @Test
    void addItem_unknownVariant_throwsNotFound() {
        authenticateOnly();
        when(productVariantRepository.findById(VARIANT_ID)).thenReturn(Optional.empty());

        assertThrows(ProductVariantNotFoundException.class,
                () -> service.addItem(EMAIL, new AddCartItemRequest(VARIANT_ID, 1)));
        verifyNoInteractions(inventoryRepository);
    }

    @Test
    void addItem_inactiveVariant_isRejected() {
        authenticateOnly();
        ProductVariant variant = mock(ProductVariant.class);
        when(productVariantRepository.findById(VARIANT_ID)).thenReturn(Optional.of(variant));

        assertThrows(IllegalArgumentException.class,
                () -> service.addItem(EMAIL, new AddCartItemRequest(VARIANT_ID, 1)));
        verifyNoInteractions(inventoryRepository);
    }

    @Test
    void addItem_inactiveParentProduct_isRejected() {
        authenticateOnly();
        ProductVariant variant = mock(ProductVariant.class);
        Product product = mock(Product.class);
        when(productVariantRepository.findById(VARIANT_ID)).thenReturn(Optional.of(variant));
        when(variant.isActive()).thenReturn(true);
        when(variant.getProduct()).thenReturn(product);

        assertThrows(IllegalArgumentException.class,
                () -> service.addItem(EMAIL, new AddCartItemRequest(VARIANT_ID, 1)));
        verifyNoInteractions(inventoryRepository);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, 100})
    void addItem_invalidQuantity_isRejected(int quantity) {
        existingCart();
        activeVariant();

        assertThrows(IllegalArgumentException.class,
                () -> service.addItem(EMAIL, new AddCartItemRequest(VARIANT_ID, quantity)));
        verifyNoInteractions(inventoryRepository);
    }

    @Test
    void addItem_combinedQuantityAbove99_isRejected() {
        Cart cart = existingCart();
        ProductVariant variant = activeVariant();
        CartItem existingItem = new CartItem(cart, variant, 98);
        when(cartItemRepository.findByCartIdAndVariantId(null, VARIANT_ID))
                .thenReturn(Optional.of(existingItem));

        assertThrows(IllegalArgumentException.class,
                () -> service.addItem(EMAIL, new AddCartItemRequest(VARIANT_ID, 2)));
        assertEquals(98, existingItem.getQuantity());
    }

    @Test
    void addItem_insufficientAvailableStock_isRejected() {
        existingCart();
        ProductVariant variant = activeVariant();
        stock(variant, 2);

        assertThrows(InsufficientStockException.class,
                () -> service.addItem(EMAIL, new AddCartItemRequest(VARIANT_ID, 3)));
        verify(cartRepository, never()).save(any(Cart.class));
    }

    @Test
    void addItem_missingInventory_isRejected() {
        existingCart();
        ProductVariant variant = activeVariant();
        when(inventoryRepository.findByVariantId(VARIANT_ID)).thenReturn(Optional.empty());

        assertThrows(InsufficientStockException.class,
                () -> service.addItem(EMAIL, new AddCartItemRequest(VARIANT_ID, 1)));
    }

    @Test
    void updateItem_changesQuantityWhenStockIsAvailable() {
        Cart cart = existingCart();
        ProductVariant variant = mock(ProductVariant.class);
        Product product = mock(Product.class);
        when(variant.getId()).thenReturn(VARIANT_ID);
        when(variant.getProduct()).thenReturn(product);
        CartItem item = new CartItem(cart, variant, 1);
        cart.addItem(item);
        when(cartItemRepository.findByIdAndCartId(ITEM_ID, null)).thenReturn(Optional.of(item));
        stock(variant, 10);
        displayPrice(variant, "30.00");

        CartResponse response = service.updateItem(EMAIL, ITEM_ID, new UpdateCartItemRequest(4));

        assertEquals(4, item.getQuantity());
        assertEquals(4, response.totalItems());
        assertEquals(new BigDecimal("120.00"), response.subtotal());
    }

    @Test
    void updateItem_missingCart_throwsNotFound() {
        authenticate();
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());

        assertThrows(CartItemNotFoundException.class,
                () -> service.updateItem(EMAIL, ITEM_ID, new UpdateCartItemRequest(1)));
    }

    @Test
    void updateItem_missingCartItem_throwsNotFound() {
        existingCart();
        when(cartItemRepository.findByIdAndCartId(ITEM_ID, null)).thenReturn(Optional.empty());

        assertThrows(CartItemNotFoundException.class,
                () -> service.updateItem(EMAIL, ITEM_ID, new UpdateCartItemRequest(1)));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 100})
    void updateItem_invalidQuantity_isRejected(int quantity) {
        Cart cart = existingCart();
        CartItem item = new CartItem(cart, mock(ProductVariant.class), 1);
        when(cartItemRepository.findByIdAndCartId(ITEM_ID, null)).thenReturn(Optional.of(item));

        assertThrows(IllegalArgumentException.class,
                () -> service.updateItem(EMAIL, ITEM_ID, new UpdateCartItemRequest(quantity)));
        assertEquals(1, item.getQuantity());
    }

    @Test
    void updateItem_insufficientAvailableStock_isRejected() {
        Cart cart = existingCart();
        ProductVariant variant = mock(ProductVariant.class);
        when(variant.getId()).thenReturn(VARIANT_ID);
        CartItem item = new CartItem(cart, variant, 1);
        when(cartItemRepository.findByIdAndCartId(ITEM_ID, null)).thenReturn(Optional.of(item));
        stock(variant, 1);

        assertThrows(InsufficientStockException.class,
                () -> service.updateItem(EMAIL, ITEM_ID, new UpdateCartItemRequest(2)));
        assertEquals(1, item.getQuantity());
    }

    @Test
    void removeItem_removesMatchingCartItem() {
        Cart cart = existingCart();
        CartItem item = new CartItem(cart, mock(ProductVariant.class), 2);
        cart.addItem(item);
        when(cartItemRepository.findByIdAndCartId(ITEM_ID, null)).thenReturn(Optional.of(item));

        CartResponse response = service.removeItem(EMAIL, ITEM_ID);

        assertTrue(cart.getItems().isEmpty());
        assertEquals(0, response.totalItems());
        assertEquals(0, response.subtotal().compareTo(BigDecimal.ZERO));
    }

    @Test
    void removeItem_missingItem_throwsNotFound() {
        existingCart();
        when(cartItemRepository.findByIdAndCartId(ITEM_ID, null)).thenReturn(Optional.empty());

        assertThrows(CartItemNotFoundException.class,
                () -> service.removeItem(EMAIL, ITEM_ID));
    }

    @Test
    void clearCart_existingCart_removesAllItems() {
        Cart cart = existingCart();
        cart.addItem(new CartItem(cart, mock(ProductVariant.class), 1));
        cart.addItem(new CartItem(cart, mock(ProductVariant.class), 2));

        service.clearCart(EMAIL);

        assertTrue(cart.getItems().isEmpty());
    }

    @Test
    void clearCart_missingCart_doesNothing() {
        authenticate();
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());

        assertDoesNotThrow(() -> service.clearCart(EMAIL));
    }

    private void authenticateOnly() {
        when(userRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(user));
    }

    private void authenticate() {
        authenticateOnly();
        when(user.getId()).thenReturn(USER_ID);
    }

    private Cart existingCart() {
        authenticate();
        Cart cart = new Cart(user);
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));
        return cart;
    }

    private ProductVariant activeVariant() {
        ProductVariant variant = mock(ProductVariant.class);
        Product product = mock(Product.class);
        when(productVariantRepository.findById(VARIANT_ID)).thenReturn(Optional.of(variant));
        when(variant.isActive()).thenReturn(true);
        when(variant.getProduct()).thenReturn(product);
        when(product.isActive()).thenReturn(true);
        when(variant.getId()).thenReturn(VARIANT_ID);
        return variant;
    }

    private void stock(ProductVariant variant, int quantity) {
        Inventory inventory = new Inventory(variant, quantity, 0);
        when(inventoryRepository.findByVariantId(VARIANT_ID)).thenReturn(Optional.of(inventory));
    }

    private void displayPrice(ProductVariant variant, String price) {
        when(variant.getPrice()).thenReturn(new BigDecimal(price));
        when(variant.getProduct().getImages()).thenReturn(List.of());
    }
}
