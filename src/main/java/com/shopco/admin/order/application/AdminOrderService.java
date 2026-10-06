package com.shopco.admin.order.application;

import com.shopco.admin.order.api.AdminOrderItemResponse;
import com.shopco.admin.order.api.AdminOrderResponse;
import com.shopco.admin.order.repository.AdminOrderRepository;
import com.shopco.order.domain.Order;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AdminOrderService {

    private final AdminOrderRepository
            orderRepository;

    public AdminOrderService(
            AdminOrderRepository orderRepository
    ) {

        this.orderRepository =
                orderRepository;
    }

    @Transactional(readOnly = true)
    public Page<AdminOrderResponse> findAll(
            String status,
            Pageable pageable
    ) {

        String normalizedStatus =
                normalizeStatus(status);

        return orderRepository
                .findAllForAdmin(
                        normalizedStatus,
                        pageable
                )
                .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public AdminOrderResponse findByOrderNumber(
            String orderNumber
    ) {

        String normalizedOrderNumber =
                normalizeOrderNumber(
                        orderNumber
                );

        Order order =
                orderRepository
                        .findByOrderNumber(
                                normalizedOrderNumber
                        )
                        .orElseThrow(
                                () ->
                                        new IllegalArgumentException(
                                                "Order does not exist."
                                        )
                        );

        return toResponse(order);
    }

    private AdminOrderResponse toResponse(
            Order order
    ) {

        var items =
                order.getItems()
                        .stream()
                        .map(item ->
                                new AdminOrderItemResponse(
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

        return new AdminOrderResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getStatus().toString(),
                items,
                order.getSubtotal(),
                order.getShippingFee(),
                order.getTotalAmount(),
                order.getCurrency(),
                order.getCreatedAt()
        );
    }

    private String normalizeStatus(
            String status
    ) {

        if (status == null
                || status.isBlank()) {

            return null;
        }

        return status
                .trim()
                .toUpperCase(
                        Locale.ROOT
                );
    }

    private String normalizeOrderNumber(
            String orderNumber
    ) {

        if (orderNumber == null
                || orderNumber.isBlank()) {

            throw new IllegalArgumentException(
                    "Order number is required."
            );
        }

        return orderNumber.trim();
    }
}