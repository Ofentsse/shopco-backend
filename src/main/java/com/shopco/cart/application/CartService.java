package com.shopco.cart.application;

import com.shopco.cart.api.AddCartItemRequest;
import com.shopco.cart.api.CartItemResponse;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
public class CartService {

    private static final int MAX_ITEM_QUANTITY = 99;

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductVariantRepository productVariantRepository;
    private final InventoryRepository inventoryRepository;
    private final UserRepository userRepository;

    public CartService(
            CartRepository cartRepository,
            CartItemRepository cartItemRepository,
            ProductVariantRepository productVariantRepository,
            InventoryRepository inventoryRepository,
            UserRepository userRepository) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.productVariantRepository = productVariantRepository;
        this.inventoryRepository = inventoryRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public CartResponse getCart(
            String email) {

        User user = findUser(email);

        return cartRepository
                .findByUserId(user.getId())
                .map(this::toResponse)
                .orElseGet(this::emptyCart);
    }

    @Transactional
    public CartResponse addItem(
            String email,
            AddCartItemRequest request) {

        User user = findUser(email);

        ProductVariant variant = findVariant(request.variantId());

        validateVariantAvailable(variant);

        Cart cart = cartRepository
                .findByUserId(user.getId())
                .orElseGet(
                        () -> cartRepository.save(
                                new Cart(user)));

        CartItem existing = cartItemRepository
                .findByCartIdAndVariantId(
                        cart.getId(),
                        variant.getId())
                .orElse(null);

        int requestedQuantity = existing == null
                ? request.quantity()
                : existing.getQuantity()
                        + request.quantity();

        validateQuantity(requestedQuantity);

        validateStock(
                variant,
                requestedQuantity);

        if (existing != null) {

            existing.setQuantity(
                    requestedQuantity);

        } else {

            CartItem item = new CartItem(
                    cart,
                    variant,
                    request.quantity());

            cart.addItem(item);
        }

        cartRepository.save(cart);

        return toResponse(cart);
    }

    @Transactional
    public CartResponse updateItem(
            String email,
            UUID itemId,
            UpdateCartItemRequest request) {

        User user = findUser(email);

        Cart cart = cartRepository
                .findByUserId(user.getId())
                .orElseThrow(
                        CartItemNotFoundException::new);

        CartItem item = cartItemRepository
                .findByIdAndCartId(
                        itemId,
                        cart.getId())
                .orElseThrow(
                        CartItemNotFoundException::new);

        validateQuantity(
                request.quantity());

        validateStock(
                item.getVariant(),
                request.quantity());

        item.setQuantity(
                request.quantity());

        return toResponse(cart);
    }

    @Transactional
    public CartResponse removeItem(
            String email,
            UUID itemId) {

        User user = findUser(email);

        Cart cart = cartRepository
                .findByUserId(user.getId())
                .orElseThrow(
                        CartItemNotFoundException::new);

        CartItem item = cartItemRepository
                .findByIdAndCartId(
                        itemId,
                        cart.getId())
                .orElseThrow(
                        CartItemNotFoundException::new);

        cart.removeItem(item);

        return toResponse(cart);
    }

    @Transactional
    public void clearCart(
            String email) {

        User user = findUser(email);

        cartRepository
                .findByUserId(user.getId())
                .ifPresent(Cart::clear);
    }

    private User findUser(
            String email) {

        return userRepository
                .findByEmailIgnoreCase(email)
                .orElseThrow(
                        () -> new IllegalStateException(
                                "Authenticated user no longer exists."));
    }

    private ProductVariant findVariant(
            UUID variantId) {

        return productVariantRepository
                .findById(variantId)
                .orElseThrow(
                        () -> new ProductVariantNotFoundException(
                                variantId));
    }

    private void validateVariantAvailable(
            ProductVariant variant) {

        if (!variant.isActive()
                || !variant.getProduct().isActive()) {

            throw new IllegalArgumentException(
                    "This product variant is not available.");
        }
    }

    private void validateQuantity(
            int quantity) {

        if (quantity < 1
                || quantity > MAX_ITEM_QUANTITY) {

            throw new IllegalArgumentException(
                    "Cart item quantity must be between 1 and 99.");
        }
    }

    private void validateStock(
            ProductVariant variant,
            int requestedQuantity) {

        Inventory inventory = inventoryRepository
                .findByVariantId(
                        variant.getId())
                .orElseThrow(
                        () -> new InsufficientStockException(
                                variant.getSku(),
                                requestedQuantity,
                                0));

        int available = inventory.getAvailableQuantity();

        if (requestedQuantity > available) {

            throw new InsufficientStockException(
                    variant.getSku(),
                    requestedQuantity,
                    available);
        }
    }

    private CartResponse toResponse(
            Cart cart) {

        List<CartItemResponse> items = cart.getItems()
                .stream()
                .map(this::toItemResponse)
                .toList();

        int totalItems = items.stream()
                .mapToInt(
                        CartItemResponse::quantity)
                .sum();

        BigDecimal subtotal = items.stream()
                .map(
                        CartItemResponse::lineTotal)
                .reduce(
                        BigDecimal.ZERO,
                        BigDecimal::add);

        return new CartResponse(
                cart.getId(),
                items,
                totalItems,
                subtotal,
                "ZAR");
    }

    private CartItemResponse toItemResponse(
            CartItem item) {

        ProductVariant variant = item.getVariant();

        Product product = variant.getProduct();

        BigDecimal unitPrice = variant.getPrice() != null
                ? variant.getPrice()
                : product.getBasePrice();

        BigDecimal lineTotal = unitPrice.multiply(
                BigDecimal.valueOf(
                        item.getQuantity()));

        int availableStock = inventoryRepository
                .findByVariantId(
                        variant.getId())
                .map(
                        Inventory::getAvailableQuantity)
                .orElse(0);

        String imageUrl = product.getImages()
                .stream()
                .filter(image -> image.isPrimaryImage())
                .findFirst()
                .map(image -> image.getImageUrl())
                .orElse(null);

        return new CartItemResponse(
                item.getId(),
                variant.getId(),
                variant.getSku(),
                product.getName(),
                product.getSlug(),
                variant.getColour(),
                variant.getSize(),
                item.getQuantity(),
                unitPrice,
                lineTotal,
                availableStock,
                imageUrl);
    }

    private CartResponse emptyCart() {

        return new CartResponse(
                null,
                List.of(),
                0,
                BigDecimal.ZERO,
                "ZAR");
    }
}