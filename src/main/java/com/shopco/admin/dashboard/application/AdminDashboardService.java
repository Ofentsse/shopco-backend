package com.shopco.admin.dashboard.application;

import com.shopco.admin.dashboard.api.AdminDashboardResponse;
import com.shopco.admin.dashboard.repository.AdminDashboardOrderRepository;
import com.shopco.admin.dashboard.repository.AdminDashboardProductRepository;
import com.shopco.admin.dashboard.repository.AdminDashboardUserRepository;
import com.shopco.newsletter.domain.NewsletterStatus;
import com.shopco.newsletter.repository.NewsletterSubscriberRepository;
import com.shopco.order.domain.OrderStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

@Service
public class AdminDashboardService {

    private static final String CURRENCY =
            "ZAR";

    private final AdminDashboardUserRepository
            userRepository;

    private final AdminDashboardProductRepository
            productRepository;

    private final AdminDashboardOrderRepository
            orderRepository;

    private final NewsletterSubscriberRepository
            newsletterRepository;

    public AdminDashboardService(
            AdminDashboardUserRepository userRepository,
            AdminDashboardProductRepository productRepository,
            AdminDashboardOrderRepository orderRepository,
            NewsletterSubscriberRepository newsletterRepository
    ) {

        this.userRepository =
                userRepository;

        this.productRepository =
                productRepository;

        this.orderRepository =
                orderRepository;

        this.newsletterRepository =
                newsletterRepository;
    }

    @Transactional(readOnly = true)
    public AdminDashboardResponse getDashboard() {

        /*
         * =====================================================
         * USERS
         * =====================================================
         */
        long totalUsers =
                userRepository
                        .countAllUsers();

        /*
         * =====================================================
         * PRODUCTS
         * =====================================================
         */
        long totalProducts =
                productRepository
                        .countAllProducts();

        long activeProducts =
                productRepository
                        .countActiveProducts();

        /*
         * =====================================================
         * ORDERS
         * =====================================================
         */
        long totalOrders =
                orderRepository
                        .countAllOrders();

        long paidOrders =
                orderRepository
                        .countByOrderStatus(
                                OrderStatus.PAID
                        );

        long pendingPaymentOrders =
                orderRepository
                        .countByOrderStatus(
                                OrderStatus.PENDING_PAYMENT
                        );

        long paymentFailedOrders =
                orderRepository
                        .countByOrderStatus(
                                OrderStatus.PAYMENT_FAILED
                        );

        long cancelledOrders =
                orderRepository
                        .countByOrderStatus(
                                OrderStatus.CANCELLED
                        );

        /*
         * =====================================================
         * REVENUE
         * =====================================================
         *
         * Only successfully PAID orders contribute
         * to recognised dashboard revenue.
         */
        BigDecimal paidRevenue =
                orderRepository
                        .sumTotalAmountByStatus(
                                OrderStatus.PAID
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

        /*
         * =====================================================
         * NEWSLETTER
         * =====================================================
         */
        long activeNewsletterSubscribers =
                newsletterRepository
                        .countByStatus(
                                NewsletterStatus.SUBSCRIBED
                        );

        /*
         * =====================================================
         * RESPONSE
         * =====================================================
         */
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