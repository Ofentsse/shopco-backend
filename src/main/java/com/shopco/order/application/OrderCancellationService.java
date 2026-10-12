package com.shopco.order.application;

import com.shopco.inventory.domain.Inventory;
import com.shopco.inventory.repository.InventoryRepository;
import com.shopco.order.api.OrderStatusResponse;
import com.shopco.order.domain.Order;
import com.shopco.order.domain.OrderItem;
import com.shopco.order.domain.OrderStatus;
import com.shopco.order.repository.OrderRepository;
import com.shopco.promotion.application.PromotionRedemptionLifecycleService;
import com.shopco.shared.exception.InvalidOrderStateException;
import com.shopco.shared.exception.OrderNotFoundException;
import com.shopco.user.domain.User;
import com.shopco.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
public class OrderCancellationService {

    private final UserRepository userRepository;

    private final OrderRepository orderRepository;

    private final InventoryRepository
            inventoryRepository;

    private final PromotionRedemptionLifecycleService
            promotionRedemptionLifecycleService;

    public OrderCancellationService(
            UserRepository userRepository,
            OrderRepository orderRepository,
            InventoryRepository inventoryRepository,
            PromotionRedemptionLifecycleService promotionRedemptionLifecycleService
    ) {

        this.userRepository =
                userRepository;

        this.orderRepository =
                orderRepository;

        this.inventoryRepository =
                inventoryRepository;

        this.promotionRedemptionLifecycleService =
                promotionRedemptionLifecycleService;
    }

    @Transactional
    public OrderStatusResponse cancel(
            String email,
            String orderNumber
    ) {

        User user =
                userRepository
                        .findByEmailIgnoreCase(
                                email
                        )
                        .orElseThrow(
                                () ->
                                        new IllegalStateException(
                                                "Authenticated user no longer exists."
                                        )
                        );

        String normalizedOrderNumber =
                normalizeOrderNumber(
                        orderNumber
                );

        /*
         * Lock the order so payment completion
         * and cancellation cannot modify it
         * simultaneously.
         */
        Order order =
                orderRepository
                        .findByOrderNumberAndUserIdForUpdate(
                                normalizedOrderNumber,
                                user.getId()
                        )
                        .orElseThrow(
                                () ->
                                        new OrderNotFoundException(
                                                normalizedOrderNumber
                                        )
                        );

        /*
         * Cancellation is idempotent.
         */
        if (order.getStatus()
                == OrderStatus.CANCELLED) {

            return toResponse(
                    order
            );
        }

        if (order.getStatus()
                != OrderStatus.PENDING_PAYMENT) {

            throw new InvalidOrderStateException(
                    "Only pending-payment orders can be cancelled."
            );
        }

        /*
         * Lock and release inventory reservations
         * in deterministic variant order.
         */
        List<OrderItem> items =
                order.getItems()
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

        /*
         * PENDING_PAYMENT -> CANCELLED
         */
        order.cancel();

        /*
         * Promotional order:
         *
         * RESERVED -> RELEASED
         */
        promotionRedemptionLifecycleService
                .release(
                        order
                );

        return toResponse(
                order
        );
    }

    private String normalizeOrderNumber(
            String orderNumber
    ) {

        if (orderNumber == null
                || orderNumber.isBlank()) {

            throw new OrderNotFoundException(
                    ""
            );
        }

        return orderNumber.trim();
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