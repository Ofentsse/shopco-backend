package com.shopco.order.api;

import com.shopco.order.domain.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderResponse(

        UUID id,

        String orderNumber,

        OrderStatus status,

        List<OrderItemResponse> items,

        BigDecimal subtotal,

        BigDecimal shippingFee,

        String promotionCode,

        BigDecimal discountAmount,

        BigDecimal totalAmount,

        String currency,

        Instant createdAt

) {
}