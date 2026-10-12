package com.shopco.admin.order.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AdminOrderResponse(

        UUID id,

        String orderNumber,

        String status,

        List<AdminOrderItemResponse> items,

        BigDecimal subtotal,

        BigDecimal shippingFee,

        BigDecimal totalAmount,

        String currency,

        Instant createdAt

) {
}