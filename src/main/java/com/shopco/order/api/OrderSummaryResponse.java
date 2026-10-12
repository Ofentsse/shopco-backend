package com.shopco.order.api;

import com.shopco.order.domain.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record OrderSummaryResponse(

        UUID id,
        String orderNumber,
        OrderStatus status,

        BigDecimal totalAmount,
        String currency,

        Instant createdAt

) {
}