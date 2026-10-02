package com.shopco.order.application;

import com.shopco.inventory.domain.Inventory;
import com.shopco.inventory.repository.InventoryRepository;
import com.shopco.order.api.OrderStatusResponse;
import com.shopco.order.api.PaymentFailureRequest;
import com.shopco.order.api.PaymentSuccessRequest;
import com.shopco.order.domain.Order;
import com.shopco.order.domain.OrderStatus;
import com.shopco.order.domain.PaymentEvent;
import com.shopco.order.domain.PaymentEventType;
import com.shopco.order.repository.OrderRepository;
import com.shopco.order.repository.PaymentEventRepository;
import com.shopco.shared.exception.InvalidOrderStateException;
import com.shopco.shared.exception.OrderNotFoundException;
import com.shopco.shared.exception.PaymentAmountMismatchException;
import com.shopco.shared.exception.PaymentEventConflictException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.Locale;

@Service
public class PaymentLifecycleService {

    private final OrderRepository orderRepository;
    private final PaymentEventRepository paymentEventRepository;
    private final InventoryRepository inventoryRepository;

    public PaymentLifecycleService(
            OrderRepository orderRepository,
            PaymentEventRepository paymentEventRepository,
            InventoryRepository inventoryRepository) {
        this.orderRepository = orderRepository;

        this.paymentEventRepository = paymentEventRepository;

        this.inventoryRepository = inventoryRepository;
    }

    @Transactional
    public OrderStatusResponse paymentSucceeded(
            String orderNumber,
            PaymentSuccessRequest request) {

        Order order = findLockedOrder(orderNumber);

        String provider = normalizeProvider(
                request.provider());

        /*
         * Provider callback idempotency.
         */
        var existingEvent = paymentEventRepository
                .findByProviderAndProviderEventId(
                        provider,
                        request.eventId().trim());

        if (existingEvent.isPresent()) {

            if (!existingEvent.get()
                    .getOrder()
                    .getId()
                    .equals(order.getId())) {

                throw new PaymentEventConflictException();
            }

            return toResponse(order);
        }

        if (request.amount()
                .compareTo(
                        order.getTotalAmount()) != 0
                ||
                !request.currency()
                        .equalsIgnoreCase(
                                order.getCurrency())) {

            throw new PaymentAmountMismatchException();
        }

        /*
         * A second successful notification
         * must never deduct stock twice.
         */
        if (order.getStatus() == OrderStatus.PAID) {

            saveSuccessEvent(
                    order,
                    provider,
                    request);

            return toResponse(order);
        }

        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {

            throw new InvalidOrderStateException(
                    "Payment cannot succeed for an order in state "
                            + order.getStatus()
                            + ".");
        }

        order.getItems()
                .stream()
                .sorted(
                        Comparator.comparing(
                                item -> item.getVariant()
                                        .getId()
                                        .toString()))
                .forEach(item -> {

                    Inventory inventory = inventoryRepository
                            .findByVariantIdForUpdate(
                                    item.getVariant()
                                            .getId())
                            .orElseThrow(
                                    () -> new IllegalStateException(
                                            "Inventory record is missing for ordered variant."));

                    inventory.commitReservation(
                            item.getQuantity());
                });

        order.markPaid();

        saveSuccessEvent(
                order,
                provider,
                request);

        return toResponse(order);
    }

    @Transactional
    public OrderStatusResponse paymentFailed(
            String orderNumber,
            PaymentFailureRequest request) {

        Order order = findLockedOrder(orderNumber);

        String provider = normalizeProvider(
                request.provider());

        var existingEvent = paymentEventRepository
                .findByProviderAndProviderEventId(
                        provider,
                        request.eventId().trim());

        if (existingEvent.isPresent()) {

            if (!existingEvent.get()
                    .getOrder()
                    .getId()
                    .equals(order.getId())) {

                throw new PaymentEventConflictException();
            }

            return toResponse(order);
        }

        /*
         * Multiple failure notifications
         * must not release stock repeatedly.
         */
        if (order.getStatus() == OrderStatus.PAYMENT_FAILED
                ||
                order.getStatus() == OrderStatus.CANCELLED) {

            paymentEventRepository.save(
                    new PaymentEvent(
                            order,
                            provider,
                            request.eventId().trim(),
                            PaymentEventType.PAYMENT_FAILED,
                            null,
                            null));

            return toResponse(order);
        }

        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {

            throw new InvalidOrderStateException(
                    "Payment cannot fail for an order in state "
                            + order.getStatus()
                            + ".");
        }

        releaseReservations(order);

        order.markPaymentFailed();

        paymentEventRepository.save(
                new PaymentEvent(
                        order,
                        provider,
                        request.eventId().trim(),
                        PaymentEventType.PAYMENT_FAILED,
                        null,
                        null));

        return toResponse(order);
    }

    private void releaseReservations(
            Order order) {

        order.getItems()
                .stream()
                .sorted(
                        Comparator.comparing(
                                item -> item.getVariant()
                                        .getId()
                                        .toString()))
                .forEach(item -> {

                    Inventory inventory = inventoryRepository
                            .findByVariantIdForUpdate(
                                    item.getVariant()
                                            .getId())
                            .orElseThrow(
                                    () -> new IllegalStateException(
                                            "Inventory record is missing for ordered variant."));

                    inventory.release(
                            item.getQuantity());
                });
    }

    private Order findLockedOrder(
            String orderNumber) {

        return orderRepository
                .findByOrderNumberForUpdate(
                        orderNumber)
                .orElseThrow(
                        () -> new OrderNotFoundException(
                                orderNumber));
    }

    private void saveSuccessEvent(
            Order order,
            String provider,
            PaymentSuccessRequest request) {

        paymentEventRepository.save(
                new PaymentEvent(
                        order,
                        provider,
                        request.eventId().trim(),
                        PaymentEventType.PAYMENT_SUCCEEDED,
                        request.amount(),
                        request.currency()
                                .toUpperCase(
                                        Locale.ROOT)));
    }

    private String normalizeProvider(
            String provider) {

        return provider
                .trim()
                .toLowerCase(
                        Locale.ROOT);
    }

    private OrderStatusResponse toResponse(
            Order order) {

        return new OrderStatusResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getStatus(),
                order.getUpdatedAt());
    }
}