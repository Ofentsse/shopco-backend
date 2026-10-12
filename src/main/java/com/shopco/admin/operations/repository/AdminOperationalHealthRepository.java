package com.shopco.admin.operations.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Repository
public class AdminOperationalHealthRepository {

    @PersistenceContext
    private EntityManager entityManager;

    public long countLowStockVariants() {

        Number result =
                (Number) entityManager
                        .createNativeQuery("""
                                SELECT COUNT(*)
                                FROM inventory
                                WHERE (
                                    quantity_on_hand
                                    - quantity_reserved
                                ) <= reorder_level
                                """)
                        .getSingleResult();

        return result.longValue();
    }

    public long countOutOfStockVariants() {

        Number result =
                (Number) entityManager
                        .createNativeQuery("""
                                SELECT COUNT(*)
                                FROM inventory
                                WHERE (
                                    quantity_on_hand
                                    - quantity_reserved
                                ) <= 0
                                """)
                        .getSingleResult();

        return result.longValue();
    }

    public long countOrdersByStatus(
            String status
    ) {

        Number result =
                (Number) entityManager
                        .createNativeQuery("""
                                SELECT COUNT(*)
                                FROM orders
                                WHERE status = :status
                                """)
                        .setParameter(
                                "status",
                                status
                        )
                        .getSingleResult();

        return result.longValue();
    }

    public long countOrdersByStatusSince(
            String status,
            Instant since
    ) {

        Number result =
                (Number) entityManager
                        .createNativeQuery("""
                                SELECT COUNT(*)
                                FROM orders
                                WHERE status = :status
                                  AND updated_at >= :since
                                """)
                        .setParameter(
                                "status",
                                status
                        )
                        .setParameter(
                                "since",
                                Timestamp.from(since)
                        )
                        .getSingleResult();

        return result.longValue();
    }

    public long countStalePendingOrders(
            Instant cutoff
    ) {

        Number result =
                (Number) entityManager
                        .createNativeQuery("""
                                SELECT COUNT(*)
                                FROM orders
                                WHERE status = 'PENDING_PAYMENT'
                                  AND created_at < :cutoff
                                """)
                        .setParameter(
                                "cutoff",
                                Timestamp.from(cutoff)
                        )
                        .getSingleResult();

        return result.longValue();
    }

    @SuppressWarnings("unchecked")
    public List<Object[]> findStalePendingOrders(
            Instant cutoff,
            int limit
    ) {

        return entityManager
                .createNativeQuery("""
                        SELECT
                            HEX(id),
                            order_number,
                            status,
                            total_amount,
                            currency,
                            created_at
                        FROM orders
                        WHERE status = 'PENDING_PAYMENT'
                          AND created_at < :cutoff
                        ORDER BY created_at ASC
                        LIMIT :limit
                        """)
                .setParameter(
                        "cutoff",
                        Timestamp.from(cutoff)
                )
                .setParameter(
                        "limit",
                        limit
                )
                .getResultList();
    }
}