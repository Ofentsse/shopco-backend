package com.shopco.order.application;

import com.shopco.cart.domain.Cart;
import com.shopco.cart.domain.CartItem;
import com.shopco.cart.repository.CartRepository;
import com.shopco.catalog.domain.Product;
import com.shopco.catalog.domain.ProductVariant;
import com.shopco.inventory.domain.Inventory;
import com.shopco.inventory.repository.InventoryRepository;
import com.shopco.order.api.CheckoutRequest;
import com.shopco.order.api.OrderItemResponse;
import com.shopco.order.api.OrderResponse;
import com.shopco.order.domain.Order;
import com.shopco.order.domain.OrderItem;
import com.shopco.order.repository.OrderRepository;
import com.shopco.shared.exception.EmptyCartException;
import com.shopco.shared.exception.InsufficientStockException;
import com.shopco.user.domain.User;
import com.shopco.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class CheckoutService {

    private static final BigDecimal SHIPPING_FEE =
            BigDecimal.ZERO;

    private final UserRepository userRepository;
    private final CartRepository cartRepository;
    private final InventoryRepository inventoryRepository;
    private final OrderRepository orderRepository;

    public CheckoutService(
            UserRepository userRepository,
            CartRepository cartRepository,
            InventoryRepository inventoryRepository,
            OrderRepository orderRepository
    ) {
        this.userRepository =
                userRepository;

        this.cartRepository =
                cartRepository;

        this.inventoryRepository =
                inventoryRepository;

        this.orderRepository =
                orderRepository;
    }

    @Transactional
    public OrderResponse checkout(
            String email,
            String idempotencyKey,
            CheckoutRequest request
    ) {

        User user =
                userRepository
                        .findByEmailIgnoreCase(email)
                        .orElseThrow(
                                () ->
                                        new IllegalStateException(
                                                "Authenticated user no longer exists."
                                        )
                        );

        /*
         * If the client retries the same checkout,
         * return the original order.
         */
        var existingOrder =
                orderRepository
                        .findByUserIdAndIdempotencyKey(
                                user.getId(),
                                idempotencyKey
                        );

        if (existingOrder.isPresent()) {
            return toResponse(
                    existingOrder.get()
            );
        }

        Cart cart =
                cartRepository
                        .findByUserId(user.getId())
                        .orElseThrow(
                                EmptyCartException::new
                        );

        if (cart.getItems().isEmpty()) {
            throw new EmptyCartException();
        }

        /*
         * Always acquire inventory locks in a
         * deterministic order.
         *
         * This reduces deadlock risk when two
         * checkouts contain the same variants.
         */
        List<CartItem> cartItems =
                cart.getItems()
                        .stream()
                        .sorted(
                                Comparator.comparing(
                                        item ->
                                                item.getVariant()
                                                        .getId()
                                                        .toString()
                                )
                        )
                        .toList();

        BigDecimal subtotal =
                BigDecimal.ZERO;

        for (CartItem cartItem : cartItems) {

            ProductVariant variant =
                    cartItem.getVariant();

            Product product =
                    variant.getProduct();

            if (!variant.isActive()
                    || !product.isActive()) {

                throw new IllegalStateException(
                        "A product in the cart is no longer available."
                );
            }

            Inventory inventory =
                    inventoryRepository
                            .findByVariantIdForUpdate(
                                    variant.getId()
                            )
                            .orElseThrow(
                                    () ->
                                            new InsufficientStockException(
                                                    variant.getSku(),
                                                    cartItem.getQuantity(),
                                                    0
                                            )
                            );

            int available =
                    inventory.getAvailableQuantity();

            if (cartItem.getQuantity()
                    > available) {

                throw new InsufficientStockException(
                        variant.getSku(),
                        cartItem.getQuantity(),
                        available
                );
            }

            BigDecimal unitPrice =
                    variant.getPrice() != null
                            ? variant.getPrice()
                            : product.getBasePrice();

            subtotal =
                    subtotal.add(
                            unitPrice.multiply(
                                    BigDecimal.valueOf(
                                            cartItem.getQuantity()
                                    )
                            )
                    );

            inventory.reserve(
                    cartItem.getQuantity()
            );
        }

        String orderNumber =
                generateOrderNumber();

        Order order =
                new Order(
                        user,
                        orderNumber,
                        subtotal,
                        SHIPPING_FEE,
                        "ZAR",

                        request.firstName().trim(),
                        request.lastName().trim(),
                        request.phone().trim(),

                        request.addressLine1().trim(),

                        normalizeNullable(
                                request.addressLine2()
                        ),

                        request.city().trim(),
                        request.province().trim(),
                        request.postalCode().trim(),

                        request.country()
                                .trim()
                                .toUpperCase(
                                        Locale.ROOT
                                ),

                        idempotencyKey
                );

        for (CartItem cartItem : cartItems) {

            ProductVariant variant =
                    cartItem.getVariant();

            Product product =
                    variant.getProduct();

            BigDecimal unitPrice =
                    variant.getPrice() != null
                            ? variant.getPrice()
                            : product.getBasePrice();

            OrderItem orderItem =
                    new OrderItem(
                            order,
                            variant,
                            product.getName(),
                            product.getSlug(),
                            variant.getSku(),
                            variant.getColour(),
                            variant.getSize(),
                            cartItem.getQuantity(),
                            unitPrice
                    );

            order.addItem(orderItem);
        }

        Order savedOrder =
                orderRepository.save(order);

        /*
         * Stock is already reserved and the
         * order now owns the purchase intent.
         */
        cart.clear();

        return toResponse(savedOrder);
    }

    private String generateOrderNumber() {

        return "SCO-" +
                UUID.randomUUID()
                        .toString()
                        .replace("-", "")
                        .substring(0, 16)
                        .toUpperCase(
                                Locale.ROOT
                        );
    }

    private String normalizeNullable(
            String value
    ) {

        if (value == null) {
            return null;
        }

        String trimmed =
                value.trim();

        return trimmed.isEmpty()
                ? null
                : trimmed;
    }

    private OrderResponse toResponse(
            Order order
    ) {

        List<OrderItemResponse> items =
                order.getItems()
                        .stream()
                        .map(item ->
                                new OrderItemResponse(
                                        item.getProductName(),
                                        item.getSku(),
                                        item.getColour(),
                                        item.getSize(),
                                        item.getQuantity(),
                                        item.getUnitPrice(),
                                        item.getLineTotal()
                                )
                        )
                        .toList();

        return new OrderResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getStatus(),
                items,
                order.getSubtotal(),
                order.getShippingFee(),
                order.getTotalAmount(),
                order.getCurrency(),
                order.getCreatedAt()
        );
    }
}