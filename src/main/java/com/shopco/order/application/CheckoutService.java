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
import com.shopco.promotion.application.AppliedPromotion;
import com.shopco.promotion.application.PromotionCheckoutService;
import com.shopco.promotion.domain.PromotionRedemption;
import com.shopco.promotion.repository.PromotionRedemptionRepository;
import com.shopco.shared.exception.EmptyCartException;
import com.shopco.shared.exception.InsufficientStockException;
import com.shopco.shared.validation.ValidationLimits;
import com.shopco.user.domain.User;
import com.shopco.user.repository.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@Validated
public class CheckoutService {

    private static final BigDecimal SHIPPING_FEE =
            BigDecimal.ZERO;

    private final UserRepository
            userRepository;

    private final CartRepository
            cartRepository;

    private final InventoryRepository
            inventoryRepository;

    private final OrderRepository
            orderRepository;

    private final PromotionCheckoutService
            promotionCheckoutService;

    private final PromotionRedemptionRepository
            promotionRedemptionRepository;

    public CheckoutService(
            UserRepository userRepository,
            CartRepository cartRepository,
            InventoryRepository inventoryRepository,
            OrderRepository orderRepository,
            PromotionCheckoutService promotionCheckoutService,
            PromotionRedemptionRepository promotionRedemptionRepository
    ) {

        this.userRepository =
                userRepository;

        this.cartRepository =
                cartRepository;

        this.inventoryRepository =
                inventoryRepository;

        this.orderRepository =
                orderRepository;

        this.promotionCheckoutService =
                promotionCheckoutService;

        this.promotionRedemptionRepository =
                promotionRedemptionRepository;
    }

    @Transactional
    public OrderResponse checkout(

            @NotBlank
            @Email
            @Size(max = ValidationLimits.EMAIL_MAX)
            String email,

            @NotBlank
            @Size(max = ValidationLimits.IDEMPOTENCY_KEY_MAX)
            String idempotencyKey,

            @NotNull
            @Valid
            CheckoutRequest request
    ) {

        String normalizedIdempotencyKey =
                idempotencyKey.trim();

        User user =
                userRepository
                        .findByEmailIgnoreCase(
                                email.trim()
                        )
                        .orElseThrow(
                                () ->
                                        new IllegalStateException(
                                                "Authenticated user no longer exists."
                                        )
                        );

        /*
         * =========================================================
         * IDEMPOTENT CHECKOUT
         * =========================================================
         *
         * Retry with the same idempotency key:
         *
         * return the existing order.
         *
         * Do not:
         *
         * reserve inventory again
         * apply promotion again
         * create another redemption
         * clear the cart again
         */
        var existingOrder =
                orderRepository
                        .findByUserIdAndIdempotencyKey(
                                user.getId(),
                                normalizedIdempotencyKey
                        );

        if (existingOrder.isPresent()) {

            return toResponse(
                    existingOrder.get()
            );
        }

        /*
         * =========================================================
         * CART
         * =========================================================
         */

        Cart cart =
                cartRepository
                        .findByUserId(
                                user.getId()
                        )
                        .orElseThrow(
                                EmptyCartException::new
                        );

        if (cart.getItems().isEmpty()) {

            throw new EmptyCartException();
        }

        /*
         * Acquire inventory locks in deterministic
         * variant-ID order.
         *
         * This reduces deadlock risk when concurrent
         * checkouts contain overlapping variants.
         */
        List<CartItem> cartItems =
                cart
                        .getItems()
                        .stream()
                        .sorted(
                                Comparator.comparing(
                                        item ->
                                                item
                                                        .getVariant()
                                                        .getId()
                                                        .toString()
                                )
                        )
                        .toList();

        /*
         * =========================================================
         * INVENTORY RESERVATION + SUBTOTAL
         * =========================================================
         */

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

        /*
         * =========================================================
         * PROMOTION
         * =========================================================
         *
         * A null/blank code produces no promotion.
         *
         * For a supplied code the promotion service:
         *
         * - locks the promotion
         * - validates applicability
         * - validates usage limits
         * - calculates the discount
         */
        AppliedPromotion appliedPromotion =
                promotionCheckoutService
                        .apply(
                                request.promotionCode(),
                                user.getId(),
                                subtotal
                        );

        String promotionCode =
                appliedPromotion == null
                        ? null
                        : appliedPromotion
                                .promotion()
                                .getCode();

        BigDecimal discountAmount =
                appliedPromotion == null
                        ? BigDecimal.ZERO
                        : appliedPromotion
                                .discountAmount();

        /*
         * =========================================================
         * ORDER
         * =========================================================
         */

        String orderNumber =
                generateOrderNumber();

        Order order =
                new Order(
                        user,
                        orderNumber,
                        subtotal,
                        SHIPPING_FEE,
                        promotionCode,
                        discountAmount,
                        "ZAR",

                        request
                                .firstName()
                                .trim(),

                        request
                                .lastName()
                                .trim(),

                        request
                                .phone()
                                .trim(),

                        request
                                .addressLine1()
                                .trim(),

                        normalizeNullable(
                                request.addressLine2()
                        ),

                        request
                                .city()
                                .trim(),

                        request
                                .province()
                                .trim(),

                        request
                                .postalCode()
                                .trim(),

                        request
                                .country()
                                .trim()
                                .toUpperCase(
                                        Locale.ROOT
                                ),

                        normalizedIdempotencyKey
                );

        /*
         * =========================================================
         * ORDER ITEM SNAPSHOT
         * =========================================================
         */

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

            order.addItem(
                    orderItem
            );
        }

        /*
         * Persist the order before creating the
         * promotion redemption because the
         * redemption belongs to this order.
         */
        Order savedOrder =
                orderRepository.save(
                        order
                );

        /*
         * =========================================================
         * PROMOTION RESERVATION
         * =========================================================
         *
         * A promotional checkout owns one
         * PromotionRedemption in RESERVED state.
         *
         * Later:
         *
         * payment success:
         * RESERVED -> REDEEMED
         *
         * payment failure / cancellation:
         * RESERVED -> RELEASED
         */
        if (appliedPromotion != null) {

            PromotionRedemption redemption =
                    new PromotionRedemption(
                            appliedPromotion
                                    .promotion(),
                            savedOrder,
                            user,
                            appliedPromotion
                                    .discountAmount()
                    );

            promotionRedemptionRepository
                    .save(
                            redemption
                    );
        }

        /*
         * Stock is already reserved and the
         * newly-created order now owns the
         * purchase intent.
         */
        cart.clear();

        return toResponse(
                savedOrder
        );
    }

    private String generateOrderNumber() {

        return "SCO-"
                + UUID.randomUUID()
                .toString()
                .replace(
                        "-",
                        ""
                )
                .substring(
                        0,
                        16
                )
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
                order
                        .getItems()
                        .stream()
                        .map(
                                item ->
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
                order.getPromotionCode(),
                order.getDiscountAmount(),
                order.getTotalAmount(),
                order.getCurrency(),
                order.getCreatedAt()
        );
    }
}