package com.shopco.admin.dashboard.application;

import com.shopco.admin.dashboard.api.AdminDashboardResponse;
import com.shopco.admin.dashboard.repository.AdminDashboardOrderRepository;
import com.shopco.admin.dashboard.repository.AdminDashboardProductRepository;
import com.shopco.admin.dashboard.repository.AdminDashboardUserRepository;
import com.shopco.newsletter.domain.NewsletterStatus;
import com.shopco.newsletter.repository.NewsletterSubscriberRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

@Service
public class AdminDashboardService {

    private static final String CURRENCY =
            "ZAR";

    private static final String STATUS_PAID =
            "PAID";

    private static final String STATUS_PENDING_PAYMENT =
            "PENDING_PAYMENT";

    private static final String STATUS_PAYMENT_FAILED =
            "PAYMENT_FAILED";

    private static final String STATUS_CANCELLED =
            "CANCELLED";

    private final AdminDashboardUserRepository
            userRepository;

    private final AdminDashboardProductRepository
            productRepository;

    private final AdminDashboardOrderRepository
            orderRepository;

    private final NewsletterSubscriberRepository
            newsletterSubscriberRepository;

    public AdminDashboardService(
            AdminDashboardUserRepository userRepository,
            AdminDashboardProductRepository productRepository,
            AdminDashboardOrderRepository orderRepository,
            NewsletterSubscriberRepository newsletterSubscriberRepository
    ) {

        this.userRepository =
                userRepository;

        this.productRepository =
                productRepository;

        this.orderRepository =
                orderRepository;

        this.newsletterSubscriberRepository =
                newsletterSubscriberRepository;
    }

    @Transactional(readOnly = true)
    public AdminDashboardResponse getDashboard() {

        long totalUsers =
                userRepository
                        .countAllUsers();

        long totalProducts =
                productRepository
                        .countAllProducts();

        long activeProducts =
                productRepository
                        .countActiveProducts();

        long totalOrders =
                orderRepository
                        .countAllOrders();

        long paidOrders =
                orderRepository
                        .countByStatus(
                                STATUS_PAID
                        );

        long pendingPaymentOrders =
                orderRepository
                        .countByStatus(
                                STATUS_PENDING_PAYMENT
                        );

        long paymentFailedOrders =
                orderRepository
                        .countByStatus(
                                STATUS_PAYMENT_FAILED
                        );

        long cancelledOrders =
                orderRepository
                        .countByStatus(
                                STATUS_CANCELLED
                        );

        BigDecimal paidRevenue =
                orderRepository
                        .sumTotalAmountByStatus(
                                STATUS_PAID
                        );

        if (paidRevenue == null) {

            paidRevenue =
                    BigDecimal.ZERO;
        }

        paidRevenue =
                paidRevenue.setScale(
                        2,
                        RoundingMode.HALF_UP
                );

        long activeNewsletterSubscribers =
                newsletterSubscriberRepository
                        .countByStatus(
                                NewsletterStatus.SUBSCRIBED
                        );

        return new AdminDashboardResponse(
                totalUsers,
                totalProducts,
                activeProducts,
                totalOrders,
                paidOrders,
                pendingPaymentOrders,
                paymentFailedOrders,
                cancelledOrders,
                paidRevenue,
                CURRENCY,
                activeNewsletterSubscribers,
                Instant.now()
        );
    }
}