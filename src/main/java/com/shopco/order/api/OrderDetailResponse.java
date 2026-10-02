package com.shopco.order.api;

import com.shopco.order.domain.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderDetailResponse(

        UUID id,
        String orderNumber,
        OrderStatus status,

        List<OrderItemResponse> items,

        BigDecimal subtotal,
        BigDecimal shippingFee,
        BigDecimal totalAmount,
        String currency,

        DeliveryAddressResponse delivery,

        Instant createdAt,
        Instant updatedAt

) {
}