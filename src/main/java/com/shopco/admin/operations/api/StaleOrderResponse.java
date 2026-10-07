package com.shopco.admin.operations.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record StaleOrderResponse(

        UUID orderId,

        String orderNumber,

        String status,

        BigDecimal totalAmount,

        String currency,

        Instant createdAt,

        long ageHours

) {
}