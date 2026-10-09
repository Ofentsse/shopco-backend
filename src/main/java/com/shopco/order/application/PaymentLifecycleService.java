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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Service
public class PaymentLifecycleService {

    private final OrderRepository orderRepository;

    private final PaymentEventRepository
            paymentEventRepository;

    private final InventoryRepository
            inventoryRepository;

    private final PromotionRedemptionLifecycleService
            promotionRedemptionLifecycleService;

    public PaymentLifecycleService(
            OrderRepository orderRepository,
            PaymentEventRepository paymentEventRepository,
            InventoryRepository inventoryRepository,
            PromotionRedemptionLifecycleService
                    promotionRedemptionLifecycleService
    ) {

        this.orderRepository =
                orderRepository;

        this.paymentEventRepository =
                paymentEventRepository;

        this.inventoryRepository =
                inventoryRepository;

        this.promotionRedemptionLifecycleService =
                promotionRedemptionLifecycleService;
    }

    /*
     * =========================================================
     * PAYMENT SUCCESS
     * =========================================================
     */
    @Transactional
    public OrderStatusResponse paymentSucceeded(
            String orderNumber,
            PaymentSuccessRequest request
    ) {

        if (request == null) {

            throw new PaymentAmountMismatchException();
        }

        Order order =
                findOrderForUpdate(
                        orderNumber
                );

        String provider =
                normalizeProvider(
                        request.provider()
                );

        String eventId =
                normalizeEventId(
                        request.eventId()
                );

        String currency =
                normalizeCurrency(
                        request.currency()
                );

        BigDecimal amount =
                normalizeAmount(
                        request.amount()
                );

        /*
         * PayFast retries use the same
         * pf_payment_id.
         *
         * Same provider + event + order:
         * harmless retry.
         *
         * Same provider + event but different
         * order:
         * payment-event conflict.
         */
        PaymentEvent existingEvent =
                paymentEventRepository
                        .findByProviderAndProviderEventId(
                                provider,
                                eventId
                        )
                        .orElse(null);

        if (existingEvent != null) {

            if (!existingEvent
                    .getOrder()
                    .getId()
                    .equals(
                            order.getId()
                    )) {

                throw new PaymentEventConflictException();
            }

            return toResponse(
                    order
            );
        }

        /*
         * Exact server-side amount and currency
         * validation.
         */
        validatePayment(
                order,
                amount,
                currency
        );

        /*
         * A PAID order receiving another,
         * previously unseen provider event ID is
         * NOT a normal retry.
         *
         * It may represent a duplicate charge and
         * should be investigated rather than being
         * silently accepted.
         */
        if (order.getStatus()
                == OrderStatus.PAID) {

            throw new PaymentEventConflictException();
        }

        /*
         * CANCELLED, PAYMENT_FAILED, etc. may not
         * be revived by a late PayFast COMPLETE.
         */
        if (order.getStatus()
                != OrderStatus.PENDING_PAYMENT) {

            throw new InvalidOrderStateException(
                    "Only pending-payment orders can be marked as paid."
            );
        }

        /*
         * Claim the provider event before changing
         * stock.
         *
         * V9 already has:
         *
         * UNIQUE(provider, provider_event_id)
         *
         * saveAndFlush() forces that constraint
         * check before stock settlement.
         *
         * Any later failure still rolls the whole
         * transaction back.
         */
        saveEvent(
                order,
                provider,
                eventId,
                PaymentEventType.PAYMENT_SUCCEEDED,
                amount,
                currency
        );

        /*
         * Deterministic inventory locking order.
         */
        List<OrderItem> items =
                order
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

        for (OrderItem item : items) {

            Inventory inventory =
                    inventoryRepository
                            .findByVariantIdForUpdate(
                                    item
                                            .getVariant()
                                            .getId()
                            )
                            .orElseThrow(
                                    () ->
                                            new IllegalStateException(
                                                    "Inventory record is missing for ordered variant."
                                            )
                            );

            /*
             * Reserved stock becomes sold stock.
             */
            inventory.commitReservation(
                    item.getQuantity()
            );
        }

        /*
         * PENDING_PAYMENT -> PAID
         */
        order.markPaid();

        /*
         * RESERVED promotion -> REDEEMED
         */
        promotionRedemptionLifecycleService
                .redeem(
                        order
                );

        return toResponse(
                order
        );
    }

    /*
     * =========================================================
     * PAYMENT FAILURE
     * =========================================================
     */
    @Transactional
    public OrderStatusResponse paymentFailed(
            String orderNumber,
            PaymentFailureRequest request
    ) {

        Order order =
                findOrderForUpdate(
                        orderNumber
                );

        String provider =
                normalizeProvider(
                        request.provider()
                );

        String eventId =
                normalizeEventId(
                        request.eventId()
                );

        PaymentEvent existingEvent =
                paymentEventRepository
                        .findByProviderAndProviderEventId(
                                provider,
                                eventId
                        )
                        .orElse(null);

        if (existingEvent != null) {

            if (!existingEvent
                    .getOrder()
                    .getId()
                    .equals(
                            order.getId()
                    )) {

                throw new PaymentEventConflictException();
            }

            return toResponse(
                    order
            );
        }

        /*
         * Already failed/cancelled means stock and
         * promotion reservations were previously
         * released.
         *
         * Record this new provider event, but do
         * not release resources twice.
         */
        if (order.getStatus()
                == OrderStatus.PAYMENT_FAILED
                || order.getStatus()
                == OrderStatus.CANCELLED) {

            saveEvent(
                    order,
                    provider,
                    eventId,
                    PaymentEventType.PAYMENT_FAILED,
                    null,
                    null
            );

            return toResponse(
                    order
            );
        }

        if (order.getStatus()
                != OrderStatus.PENDING_PAYMENT) {

            throw new InvalidOrderStateException(
                    "Only pending-payment orders can fail payment."
            );
        }

        /*
         * Claim the event first.
         */
        saveEvent(
                order,
                provider,
                eventId,
                PaymentEventType.PAYMENT_FAILED,
                null,
                null
        );

        List<OrderItem> items =
                order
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

        for (OrderItem item : items) {

            Inventory inventory =
                    inventoryRepository
                            .findByVariantIdForUpdate(
                                    item
                                            .getVariant()
                                            .getId()
                            )
                            .orElseThrow(
                                    () ->
                                            new IllegalStateException(
                                                    "Inventory record is missing for ordered variant."
                                            )
                            );

            inventory.release(
                    item.getQuantity()
            );
        }

        order.markPaymentFailed();

        /*
         * RESERVED promotion -> RELEASED
         */
        promotionRedemptionLifecycleService
                .release(
                        order
                );

        return toResponse(
                order
        );
    }

    /*
     * =========================================================
     * ORDER LOOKUP
     * =========================================================
     */
    private Order findOrderForUpdate(
            String orderNumber
    ) {

        if (orderNumber == null
                || orderNumber.isBlank()) {

            throw new OrderNotFoundException(
                    ""
            );
        }

        String normalized =
                orderNumber.trim();

        return orderRepository
                .findByOrderNumberForUpdate(
                        normalized
                )
                .orElseThrow(
                        () ->
                                new OrderNotFoundException(
                                        normalized
                                )
                );
    }

    /*
     * =========================================================
     * PAYMENT VALIDATION
     * =========================================================
     */
    private void validatePayment(
            Order order,
            BigDecimal amount,
            String currency
    ) {

        boolean amountMatches =
                order
                        .getTotalAmount()
                        .compareTo(
                                amount
                        ) == 0;

        boolean currencyMatches =
                order
                        .getCurrency()
                        .equalsIgnoreCase(
                                currency
                        );

        if (!amountMatches
                || !currencyMatches) {

            throw new PaymentAmountMismatchException();
        }
    }

    private BigDecimal normalizeAmount(
            BigDecimal amount
    ) {

        if (amount == null
                || amount.signum() < 0) {

            throw new PaymentAmountMismatchException();
        }

        try {

            return amount.setScale(
                    2,
                    RoundingMode.UNNECESSARY
            );

        } catch (
                ArithmeticException exception
        ) {

            throw new PaymentAmountMismatchException();
        }
    }

    /*
     * =========================================================
     * PAYMENT EVENT
     * =========================================================
     */
    private void saveEvent(
            Order order,
            String provider,
            String providerEventId,
            PaymentEventType eventType,
            BigDecimal amount,
            String currency
    ) {

        PaymentEvent event =
                new PaymentEvent(
                        order,
                        provider,
                        providerEventId,
                        eventType,
                        amount,
                        currency
                );

        try {

            /*
             * Force the unique constraint:
             *
             * UNIQUE(provider, provider_event_id)
             */
            paymentEventRepository
                    .saveAndFlush(
                            event
                    );

        } catch (
                DataIntegrityViolationException exception
        ) {

            throw new PaymentEventConflictException();
        }
    }

    private String normalizeProvider(
            String provider
    ) {

        if (provider == null
                || provider.isBlank()) {

            throw new IllegalArgumentException(
                    "Payment provider is required."
            );
        }

        String normalized =
                provider
                        .trim()
                        .toLowerCase(
                                Locale.ROOT
                        );

        if (normalized.length() > 50) {

            throw new IllegalArgumentException(
                    "Payment provider is too long."
            );
        }

        return normalized;
    }

    private String normalizeEventId(
            String eventId
    ) {

        if (eventId == null
                || eventId.isBlank()) {

            throw new IllegalArgumentException(
                    "Payment event ID is required."
            );
        }

        String normalized =
                eventId.trim();

        if (normalized.length() > 150) {

            throw new IllegalArgumentException(
                    "Payment event ID is too long."
            );
        }

        return normalized;
    }

    private String normalizeCurrency(
            String currency
    ) {

        if (currency == null
                || currency.isBlank()) {

            throw new PaymentAmountMismatchException();
        }

        String normalized =
                currency
                        .trim()
                        .toUpperCase(
                                Locale.ROOT
                        );

        if (normalized.length() != 3) {

            throw new PaymentAmountMismatchException();
        }

        return normalized;
    }

    private OrderStatusResponse toResponse(
            Order order
    ) {

        return new OrderStatusResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getStatus(),
                order.getUpdatedAt()
        );
    }
}