package com.shopco.admin.operations.api;

import java.time.Instant;

public record AdminOperationalHealthResponse(

        String status,

        long lowStockVariants,

        long outOfStockVariants,

        long pendingPaymentOrders,

        long stalePendingOrders,

        long paymentFailedOrders,

        long paymentFailuresLast24Hours,

        int staleOrderThresholdHours,

        Instant generatedAt

) {
}