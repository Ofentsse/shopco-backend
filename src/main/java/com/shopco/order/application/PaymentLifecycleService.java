package com.shopco.order.application;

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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Service
public class PaymentLifecycleService {

        private final OrderRepository orderRepository;

        private final PaymentEventRepository paymentEventRepository;

        private final InventoryRepository inventoryRepository;

        private final PromotionRedemptionLifecycleService promotionRedemptionLifecycleService;

        public PaymentLifecycleService(
                        OrderRepository orderRepository,
                        PaymentEventRepository paymentEventRepository,
                        InventoryRepository inventoryRepository,
                        PromotionRedemptionLifecycleService promotionRedemptionLifecycleService) {

                this.orderRepository = orderRepository;

                this.paymentEventRepository = paymentEventRepository;

                this.inventoryRepository = inventoryRepository;

                this.promotionRedemptionLifecycleService = promotionRedemptionLifecycleService;
        }

        /*
         * =========================================================
         * PAYMENT SUCCESS
         * =========================================================
         */
        @Transactional
        public OrderStatusResponse paymentSucceeded(
                        String orderNumber,
                        PaymentSuccessRequest request) {

                Order order = findOrderForUpdate(
                                orderNumber);

                String provider = normalizeProvider(
                                request.provider());

                String eventId = normalizeEventId(
                                request.eventId());

                /*
                 * Provider event IDs are idempotency keys.
                 *
                 * A duplicate event for the same order is safe.
                 * The same provider/event ID against another
                 * order is a conflict.
                 */
                PaymentEvent existingEvent = paymentEventRepository
                                .findByProviderAndProviderEventId(
                                                provider,
                                                eventId)
                                .orElse(null);

                if (existingEvent != null) {

                        if (!existingEvent
                                        .getOrder()
                                        .getId()
                                        .equals(
                                                        order.getId())) {

                                throw new PaymentEventConflictException();
                        }

                        return toResponse(
                                        order);
                }

                /*
                 * Never trust the payment provider amount
                 * blindly.
                 *
                 * It must exactly match the final server-side
                 * order total, which now already includes any
                 * promotion discount.
                 */
                validatePayment(
                                order,
                                request.amount(),
                                request.currency());

                /*
                 * The order may already have been marked paid
                 * by another valid provider event.
                 *
                 * Do not commit inventory twice.
                 *
                 * We still record this previously unseen event.
                 */
                if (order.getStatus() == OrderStatus.PAID) {

                        saveEvent(
                                        order,
                                        provider,
                                        eventId,
                                        PaymentEventType.PAYMENT_SUCCEEDED,
                                        request.amount(),
                                        normalizeCurrency(
                                                        request.currency()));

                        /*
                         * Idempotent at promotion level too.
                         */
                        promotionRedemptionLifecycleService
                                        .redeem(
                                                        order);

                        return toResponse(
                                        order);
                }

                if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {

                        throw new InvalidOrderStateException(
                                        "Only pending-payment orders can be marked as paid.");
                }

                /*
                 * Lock inventory in deterministic order
                 * before finalizing reservations.
                 */
                List<OrderItem> items = order.getItems()
                                .stream()
                                .sorted(
                                                Comparator.comparing(
                                                                item -> item
                                                                                .getVariant()
                                                                                .getId()
                                                                                .toString()))
                                .toList();

                for (OrderItem item : items) {

                        Inventory inventory = inventoryRepository
                                        .findByVariantIdForUpdate(
                                                        item
                                                                        .getVariant()
                                                                        .getId())
                                        .orElseThrow(
                                                        () -> new IllegalStateException(
                                                                        "Inventory record is missing for ordered variant."));

                        /*
                         * Reserved inventory now becomes an
                         * actual completed sale.
                         */
                        inventory.commitReservation(
                                        item.getQuantity());
                }

                /*
                 * PENDING_PAYMENT -> PAID
                 */
                order.markPaid();

                /*
                 * Promotion:
                 *
                 * RESERVED -> REDEEMED
                 */
                promotionRedemptionLifecycleService
                                .redeem(
                                                order);

                saveEvent(
                                order,
                                provider,
                                eventId,
                                PaymentEventType.PAYMENT_SUCCEEDED,
                                request.amount(),
                                normalizeCurrency(
                                                request.currency()));

                return toResponse(
                                order);
        }

        /*
         * =========================================================
         * PAYMENT FAILURE
         * =========================================================
         */
        @Transactional
        public OrderStatusResponse paymentFailed(
                        String orderNumber,
                        PaymentFailureRequest request) {

                Order order = findOrderForUpdate(
                                orderNumber);

                String provider = normalizeProvider(
                                request.provider());

                String eventId = normalizeEventId(
                                request.eventId());

                PaymentEvent existingEvent = paymentEventRepository
                                .findByProviderAndProviderEventId(
                                                provider,
                                                eventId)
                                .orElse(null);

                if (existingEvent != null) {

                        if (!existingEvent
                                        .getOrder()
                                        .getId()
                                        .equals(
                                                        order.getId())) {

                                throw new PaymentEventConflictException();
                        }

                        return toResponse(
                                        order);
                }

                /*
                 * A previous failure already released
                 * inventory and the coupon.
                 *
                 * A cancelled order has also already had
                 * its reservation released.
                 *
                 * Record the provider event, but do not
                 * release anything twice.
                 */
                if (order.getStatus() == OrderStatus.PAYMENT_FAILED
                                || order.getStatus() == OrderStatus.CANCELLED) {

                        saveEvent(
                                        order,
                                        provider,
                                        eventId,
                                        PaymentEventType.PAYMENT_FAILED,
                                        null,
                                        null);

                        return toResponse(
                                        order);
                }

                if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {

                        throw new InvalidOrderStateException(
                                        "Only pending-payment orders can fail payment.");
                }

                /*
                 * Release inventory reservations in a
                 * deterministic locking order.
                 */
                List<OrderItem> items = order.getItems()
                                .stream()
                                .sorted(
                                                Comparator.comparing(
                                                                item -> item
                                                                                .getVariant()
                                                                                .getId()
                                                                                .toString()))
                                .toList();

                for (OrderItem item : items) {

                        Inventory inventory = inventoryRepository
                                        .findByVariantIdForUpdate(
                                                        item
                                                                        .getVariant()
                                                                        .getId())
                                        .orElseThrow(
                                                        () -> new IllegalStateException(
                                                                        "Inventory record is missing for ordered variant."));

                        inventory.release(
                                        item.getQuantity());
                }

                /*
                 * PENDING_PAYMENT -> PAYMENT_FAILED
                 */
                order.markPaymentFailed();

                /*
                 * Promotion:
                 *
                 * RESERVED -> RELEASED
                 */
                promotionRedemptionLifecycleService
                                .release(
                                                order);

                saveEvent(
                                order,
                                provider,
                                eventId,
                                PaymentEventType.PAYMENT_FAILED,
                                null,
                                null);

                return toResponse(
                                order);
        }

        /*
         * =========================================================
         * ORDER LOOKUP WITH PESSIMISTIC LOCK
         * =========================================================
         */
        private Order findOrderForUpdate(
                        String orderNumber) {

                if (orderNumber == null
                                || orderNumber.isBlank()) {

                        throw new OrderNotFoundException(
                                        "");
                }

                String normalized = orderNumber.trim();

                return orderRepository
                                .findByOrderNumberForUpdate(
                                                normalized)
                                .orElseThrow(
                                                () -> new OrderNotFoundException(
                                                                normalized));
        }

        /*
         * =========================================================
         * PAYMENT AMOUNT + CURRENCY VALIDATION
         * =========================================================
         */
        private void validatePayment(
                        Order order,
                        BigDecimal amount,
                        String currency) {

                if (amount == null
                                || currency == null
                                || currency.isBlank()) {

                        throw new PaymentAmountMismatchException();
                }

                String normalizedCurrency = normalizeCurrency(
                                currency);

                boolean amountMatches = order
                                .getTotalAmount()
                                .compareTo(
                                                amount) == 0;

                boolean currencyMatches = order
                                .getCurrency()
                                .equalsIgnoreCase(
                                                normalizedCurrency);

                if (!amountMatches
                                || !currencyMatches) {

                        throw new PaymentAmountMismatchException();
                }
        }

        /*
         * =========================================================
         * EVENT PERSISTENCE
         * =========================================================
         */
        private void saveEvent(
                        Order order,
                        String provider,
                        String providerEventId,
                        PaymentEventType eventType,
                        BigDecimal amount,
                        String currency) {

                PaymentEvent event = new PaymentEvent(
                                order,
                                provider,
                                providerEventId,
                                eventType,
                                amount,
                                currency);

                paymentEventRepository.save(
                                event);
        }

        /*
         * =========================================================
         * PROVIDER NORMALIZATION
         * =========================================================
         */
        private String normalizeProvider(
                        String provider) {

                if (provider == null
                                || provider.isBlank()) {

                        throw new IllegalArgumentException(
                                        "Payment provider is required.");
                }

                return provider
                                .trim()
                                .toLowerCase(
                                                Locale.ROOT);
        }

        /*
         * =========================================================
         * PROVIDER EVENT ID NORMALIZATION
         * =========================================================
         */
        private String normalizeEventId(
                        String eventId) {

                if (eventId == null
                                || eventId.isBlank()) {

                        throw new IllegalArgumentException(
                                        "Payment event ID is required.");
                }

                return eventId.trim();
        }

        /*
         * =========================================================
         * CURRENCY NORMALIZATION
         * =========================================================
         */
        private String normalizeCurrency(
                        String currency) {

                if (currency == null
                                || currency.isBlank()) {

                        throw new PaymentAmountMismatchException();
                }

                return currency
                                .trim()
                                .toUpperCase(
                                                Locale.ROOT);
        }

        /*
         * =========================================================
         * RESPONSE
         * =========================================================
         */
        private OrderStatusResponse toResponse(
                        Order order) {

                return new OrderStatusResponse(
                                order.getId(),
                                order.getOrderNumber(),
                                order.getStatus(),
                                order.getUpdatedAt());
        }
}