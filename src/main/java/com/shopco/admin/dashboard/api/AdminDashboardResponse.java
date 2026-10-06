package com.shopco.admin.dashboard.api;

import java.math.BigDecimal;
import java.time.Instant;

public record AdminDashboardResponse(

        long totalUsers,

        long totalProducts,

        long activeProducts,

        long totalOrders,

        long paidOrders,

        long pendingPaymentOrders,

        long paymentFailedOrders,

        long cancelledOrders,

        BigDecimal paidRevenue,

        String currency,

        long activeNewsletterSubscribers,

        Instant generatedAt

) {
}