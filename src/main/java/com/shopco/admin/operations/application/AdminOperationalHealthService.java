package com.shopco.admin.operations.application;

import com.shopco.admin.operations.api.AdminOperationalHealthResponse;
import com.shopco.admin.operations.api.StaleOrderResponse;
import com.shopco.admin.operations.repository.AdminOperationalHealthRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class AdminOperationalHealthService {

    private static final String STATUS_PENDING_PAYMENT =
            "PENDING_PAYMENT";

    private static final String STATUS_PAYMENT_FAILED =
            "PAYMENT_FAILED";

    private static final int DEFAULT_STALE_RESULT_LIMIT =
            100;

    private final AdminOperationalHealthRepository
            repository;

    private final int staleOrderThresholdHours;

    public AdminOperationalHealthService(
            AdminOperationalHealthRepository repository,

            @Value(
                    "${admin.operations.stale-pending-order-hours:24}"
            )
            int staleOrderThresholdHours
    ) {

        if (staleOrderThresholdHours < 1) {

            throw new IllegalArgumentException(
                    "Stale pending-order threshold must be at least one hour."
            );
        }

        this.repository =
                repository;

        this.staleOrderThresholdHours =
                staleOrderThresholdHours;
    }

    @Transactional(readOnly = true)
    public AdminOperationalHealthResponse getHealth() {

        Instant now =
                Instant.now();

        Instant staleCutoff =
                now.minus(
                        Duration.ofHours(
                                staleOrderThresholdHours
                        )
                );

        Instant last24Hours =
                now.minus(
                        Duration.ofHours(24)
                );

        long lowStockVariants =
                repository
                        .countLowStockVariants();

        long outOfStockVariants =
                repository
                        .countOutOfStockVariants();

        long pendingPaymentOrders =
                repository
                        .countOrdersByStatus(
                                STATUS_PENDING_PAYMENT
                        );

        long stalePendingOrders =
                repository
                        .countStalePendingOrders(
                                staleCutoff
                        );

        long paymentFailedOrders =
                repository
                        .countOrdersByStatus(
                                STATUS_PAYMENT_FAILED
                        );

        long paymentFailuresLast24Hours =
                repository
                        .countOrdersByStatusSince(
                                STATUS_PAYMENT_FAILED,
                                last24Hours
                        );

        String operationalStatus =
                determineOperationalStatus(
                        outOfStockVariants,
                        stalePendingOrders,
                        paymentFailuresLast24Hours
                );

        return new AdminOperationalHealthResponse(
                operationalStatus,
                lowStockVariants,
                outOfStockVariants,
                pendingPaymentOrders,
                stalePendingOrders,
                paymentFailedOrders,
                paymentFailuresLast24Hours,
                staleOrderThresholdHours,
                now
        );
    }

    @Transactional(readOnly = true)
    public List<StaleOrderResponse> findStaleOrders() {

        Instant now =
                Instant.now();

        Instant cutoff =
                now.minus(
                        Duration.ofHours(
                                staleOrderThresholdHours
                        )
                );

        return repository
                .findStalePendingOrders(
                        cutoff,
                        DEFAULT_STALE_RESULT_LIMIT
                )
                .stream()
                .map(row ->
                        toStaleOrderResponse(
                                row,
                                now
                        )
                )
                .toList();
    }

    private String determineOperationalStatus(
            long outOfStockVariants,
            long stalePendingOrders,
            long recentPaymentFailures
    ) {

        if (outOfStockVariants > 0
                || stalePendingOrders > 0
                || recentPaymentFailures > 0) {

            return "ATTENTION";
        }

        return "HEALTHY";
    }

    private StaleOrderResponse toStaleOrderResponse(
            Object[] row,
            Instant now
    ) {

        UUID orderId =
                uuidFromHex(
                        (String) row[0]
                );

        String orderNumber =
                (String) row[1];

        String status =
                (String) row[2];

        BigDecimal totalAmount =
                (BigDecimal) row[3];

        String currency =
                (String) row[4];

        Instant createdAt =
                toInstant(
                        row[5]
                );

        long ageHours =
                Duration
                        .between(
                                createdAt,
                                now
                        )
                        .toHours();

        return new StaleOrderResponse(
                orderId,
                orderNumber,
                status,
                totalAmount,
                currency,
                createdAt,
                ageHours
        );
    }

    private Instant toInstant(
            Object value
    ) {

        if (value instanceof Timestamp timestamp) {

            return timestamp.toInstant();
        }

        if (value instanceof Instant instant) {

            return instant;
        }

        throw new IllegalStateException(
                "Unsupported timestamp type returned by database."
        );
    }

    private UUID uuidFromHex(
            String value
    ) {

        if (value == null
                || value.length() != 32) {

            throw new IllegalStateException(
                    "Invalid order UUID returned by database."
            );
        }

        String formatted =
                value.substring(0, 8)
                        + "-"
                        + value.substring(8, 12)
                        + "-"
                        + value.substring(12, 16)
                        + "-"
                        + value.substring(16, 20)
                        + "-"
                        + value.substring(20);

        return UUID.fromString(
                formatted
        );
    }
}