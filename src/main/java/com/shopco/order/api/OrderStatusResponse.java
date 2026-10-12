package com.shopco.order.api;

import com.shopco.order.domain.OrderStatus;

import java.time.Instant;
import java.util.UUID;

public record OrderStatusResponse(

        UUID id,
        String orderNumber,
        OrderStatus status,
        Instant updatedAt

) {
}