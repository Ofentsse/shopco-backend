package com.shopco.order.application;

import com.shopco.order.api.DeliveryAddressResponse;
import com.shopco.order.api.OrderDetailResponse;
import com.shopco.order.api.OrderItemResponse;
import com.shopco.order.api.OrderSummaryResponse;
import com.shopco.order.domain.Order;
import com.shopco.order.repository.OrderRepository;
import com.shopco.shared.exception.OrderNotFoundException;
import com.shopco.user.domain.User;
import com.shopco.user.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderQueryService {

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;

    public OrderQueryService(
            OrderRepository orderRepository,
            UserRepository userRepository
    ) {
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public Page<OrderSummaryResponse> getOrders(
            String email,
            Pageable pageable
    ) {
        User user = findUser(email);

        return orderRepository
                .findAllByUserIdOrderByCreatedAtDesc(
                        user.getId(),
                        pageable
                )
                .map(this::toSummary);
    }

    @Transactional(readOnly = true)
    public OrderDetailResponse getOrder(
            String email,
            String orderNumber
    ) {
        User user = findUser(email);

        Order order =
                orderRepository
                        .findByOrderNumberAndUserId(
                                orderNumber,
                                user.getId()
                        )
                        .orElseThrow(
                                () ->
                                        new OrderNotFoundException(
                                                orderNumber
                                        )
                        );

        return toDetail(order);
    }

    private User findUser(
            String email
    ) {
        return userRepository
                .findByEmailIgnoreCase(email)
                .orElseThrow(
                        () ->
                                new IllegalStateException(
                                        "Authenticated user no longer exists."
                                )
                );
    }

    private OrderSummaryResponse toSummary(
            Order order
    ) {
        return new OrderSummaryResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getStatus(),
                order.getTotalAmount(),
                order.getCurrency(),
                order.getCreatedAt()
        );
    }

    private OrderDetailResponse toDetail(
            Order order
    ) {
        var items =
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

        DeliveryAddressResponse delivery =
                new DeliveryAddressResponse(
                        order.getDeliveryFirstName(),
                        order.getDeliveryLastName(),
                        order.getDeliveryPhone(),
                        order.getDeliveryAddressLine1(),
                        order.getDeliveryAddressLine2(),
                        order.getDeliveryCity(),
                        order.getDeliveryProvince(),
                        order.getDeliveryPostalCode(),
                        order.getDeliveryCountry()
                );

        return new OrderDetailResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getStatus(),
                items,
                order.getSubtotal(),
                order.getShippingFee(),
                order.getTotalAmount(),
                order.getCurrency(),
                delivery,
                order.getCreatedAt(),
                order.getUpdatedAt()
        );
    }
}