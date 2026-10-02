package com.shopco.order.application;

import com.shopco.inventory.domain.Inventory;
import com.shopco.inventory.repository.InventoryRepository;
import com.shopco.order.api.OrderStatusResponse;
import com.shopco.order.domain.Order;
import com.shopco.order.domain.OrderStatus;
import com.shopco.order.repository.OrderRepository;
import com.shopco.shared.exception.InvalidOrderStateException;
import com.shopco.shared.exception.OrderNotFoundException;
import com.shopco.user.domain.User;
import com.shopco.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;

@Service
public class OrderCancellationService {

    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final InventoryRepository inventoryRepository;

    public OrderCancellationService(
            UserRepository userRepository,
            OrderRepository orderRepository,
            InventoryRepository inventoryRepository) {
        this.userRepository = userRepository;

        this.orderRepository = orderRepository;

        this.inventoryRepository = inventoryRepository;
    }

    @Transactional
    public OrderStatusResponse cancel(
            String email,
            String orderNumber) {

        User user = userRepository
                .findByEmailIgnoreCase(email)
                .orElseThrow(
                        () -> new IllegalStateException(
                                "Authenticated user no longer exists."));

        Order order = orderRepository
                .findByOrderNumberAndUserIdForUpdate(
                        orderNumber,
                        user.getId())
                .orElseThrow(
                        () -> new OrderNotFoundException(
                                orderNumber));

        if (order.getStatus() == OrderStatus.CANCELLED) {

            return toResponse(order);
        }

        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {

            throw new InvalidOrderStateException(
                    "Only pending-payment orders can be cancelled.");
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

                    inventory.release(
                            item.getQuantity());
                });

        order.cancel();

        return toResponse(order);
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