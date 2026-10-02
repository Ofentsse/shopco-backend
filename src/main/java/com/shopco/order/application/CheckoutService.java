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

        private static final BigDecimal SHIPPING_FEE = BigDecimal.ZERO;

        private final UserRepository userRepository;

        private final CartRepository cartRepository;

        private final InventoryRepository inventoryRepository;

        private final OrderRepository orderRepository;

        private final PromotionCheckoutService promotionCheckoutService;

        private final PromotionRedemptionRepository promotionRedemptionRepository;

        public CheckoutService(
                        UserRepository userRepository,
                        CartRepository cartRepository,
                        InventoryRepository inventoryRepository,
                        OrderRepository orderRepository,
                        PromotionCheckoutService promotionCheckoutService,
                        PromotionRedemptionRepository promotionRedemptionRepository) {

                this.userRepository = userRepository;

                this.cartRepository = cartRepository;

                this.inventoryRepository = inventoryRepository;

                this.orderRepository = orderRepository;

                this.promotionCheckoutService = promotionCheckoutService;

                this.promotionRedemptionRepository = promotionRedemptionRepository;
        }

        @Transactional
        public OrderResponse checkout(
                        String email,
                        String idempotencyKey,
                        CheckoutRequest request) {

                User user = userRepository
                                .findByEmailIgnoreCase(
                                                email)
                                .orElseThrow(
                                                () -> new IllegalStateException(
                                                                "Authenticated user no longer exists."));

                /*
                 * If the client retries the same checkout,
                 * return the already-created order.
                 *
                 * This prevents duplicate orders,
                 * inventory reservations and promotion
                 * reservations.
                 */
                var existingOrder = orderRepository
                                .findByUserIdAndIdempotencyKey(
                                                user.getId(),
                                                idempotencyKey);

                if (existingOrder.isPresent()) {

                        return toResponse(
                                        existingOrder.get());
                }

                Cart cart = cartRepository
                                .findByUserId(
                                                user.getId())
                                .orElseThrow(
                                                EmptyCartException::new);

                if (cart.getItems().isEmpty()) {

                        throw new EmptyCartException();
                }

                /*
                 * Always acquire inventory locks
                 * in deterministic variant order.
                 *
                 * This reduces deadlock risk when
                 * concurrent checkouts contain the
                 * same product variants.
                 */
                List<CartItem> cartItems = cart.getItems()
                                .stream()
                                .sorted(
                                                Comparator.comparing(
                                                                item -> item
                                                                                .getVariant()
                                                                                .getId()
                                                                                .toString()))
                                .toList();

                /*
                 * The subtotal is always recalculated
                 * from server-side product prices.
                 *
                 * Never trust a subtotal supplied by
                 * the frontend.
                 */
                BigDecimal subtotal = BigDecimal.ZERO;

                /*
                 * Validate products and inventory,
                 * recalculate prices and reserve stock.
                 */
                for (CartItem cartItem : cartItems) {

                        ProductVariant variant = cartItem.getVariant();

                        Product product = variant.getProduct();

                        if (!variant.isActive()
                                        || !product.isActive()) {

                                throw new IllegalStateException(
                                                "A product in the cart is no longer available.");
                        }

                        Inventory inventory = inventoryRepository
                                        .findByVariantIdForUpdate(
                                                        variant.getId())
                                        .orElseThrow(
                                                        () -> new InsufficientStockException(
                                                                        variant.getSku(),
                                                                        cartItem.getQuantity(),
                                                                        0));

                        int available = inventory
                                        .getAvailableQuantity();

                        if (cartItem.getQuantity() > available) {

                                throw new InsufficientStockException(
                                                variant.getSku(),
                                                cartItem.getQuantity(),
                                                available);
                        }

                        BigDecimal unitPrice = variant.getPrice() != null
                                        ? variant.getPrice()
                                        : product.getBasePrice();

                        BigDecimal lineTotal = unitPrice.multiply(
                                        BigDecimal.valueOf(
                                                        cartItem.getQuantity()));

                        subtotal = subtotal.add(
                                        lineTotal);

                        /*
                         * Inventory is reserved here.
                         *
                         * Because checkout is transactional,
                         * if promotion validation or order
                         * creation later fails, this reservation
                         * is rolled back.
                         */
                        inventory.reserve(
                                        cartItem.getQuantity());
                }

                /*
                 * Apply the promotion against the
                 * authoritative server-calculated subtotal.
                 *
                 * apply(...) returns null when no promotion
                 * code was supplied.
                 */
                AppliedPromotion appliedPromotion = promotionCheckoutService.apply(
                                request.promotionCode(),
                                user.getId(),
                                subtotal);

                String promotionCode = appliedPromotion == null
                                ? null
                                : appliedPromotion.code();

                BigDecimal discountAmount = appliedPromotion == null
                                ? BigDecimal.ZERO
                                : appliedPromotion
                                                .discountAmount();

                String orderNumber = generateOrderNumber();

                /*
                 * Create the order using the final
                 * server-calculated promotion values.
                 */
                Order order = new Order(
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
                                                request.addressLine2()),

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
                                                                Locale.ROOT),

                                idempotencyKey);

                /*
                 * Snapshot every cart item into
                 * the order.
                 */
                for (CartItem cartItem : cartItems) {

                        ProductVariant variant = cartItem.getVariant();

                        Product product = variant.getProduct();

                        BigDecimal unitPrice = variant.getPrice() != null
                                        ? variant.getPrice()
                                        : product.getBasePrice();

                        OrderItem orderItem = new OrderItem(
                                        order,

                                        variant,

                                        product.getName(),

                                        product.getSlug(),

                                        variant.getSku(),

                                        variant.getColour(),

                                        variant.getSize(),

                                        cartItem.getQuantity(),

                                        unitPrice);

                        order.addItem(
                                        orderItem);
                }

                /*
                 * Persist the order and its items.
                 */
                Order savedOrder = orderRepository.save(
                                order);

                /*
                 * A promotion is reserved only after
                 * the order has successfully been created.
                 *
                 * RESERVED does not yet mean the promotion
                 * has been redeemed.
                 *
                 * Payment success will later change:
                 *
                 * RESERVED -> REDEEMED
                 *
                 * cancellation/payment failure:
                 *
                 * RESERVED -> RELEASED
                 */
                if (appliedPromotion != null) {

                        PromotionRedemption redemption = new PromotionRedemption(
                                        appliedPromotion
                                                        .promotion(),

                                        savedOrder,

                                        user,

                                        appliedPromotion
                                                        .discountAmount());

                        promotionRedemptionRepository
                                        .save(
                                                        redemption);
                }

                /*
                 * Stock is already reserved and the
                 * order now owns the purchase intent.
                 *
                 * The cart can safely be cleared.
                 */
                cart.clear();

                return toResponse(
                                savedOrder);
        }

        private String generateOrderNumber() {

                return "SCO-"
                                + UUID.randomUUID()
                                                .toString()
                                                .replace(
                                                                "-",
                                                                "")
                                                .substring(
                                                                0,
                                                                16)
                                                .toUpperCase(
                                                                Locale.ROOT);
        }

        private String normalizeNullable(
                        String value) {

                if (value == null) {
                        return null;
                }

                String trimmed = value.trim();

                return trimmed.isEmpty()
                                ? null
                                : trimmed;
        }

        private OrderResponse toResponse(
                        Order order) {

                List<OrderItemResponse> items = order.getItems()
                                .stream()
                                .map(
                                                item -> new OrderItemResponse(
                                                                item.getProductName(),
                                                                item.getSku(),
                                                                item.getColour(),
                                                                item.getSize(),
                                                                item.getQuantity(),
                                                                item.getUnitPrice(),
                                                                item.getLineTotal()))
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

                                order.getCreatedAt());
        }
}