package com.shopco.order.repository;

import com.shopco.order.domain.Order;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface OrderRepository
                extends JpaRepository<Order, UUID> {

        Optional<Order> findByUserIdAndIdempotencyKey(
                        UUID userId,
                        String idempotencyKey);

        Page<Order> findAllByUserIdOrderByCreatedAtDesc(
                        UUID userId,
                        Pageable pageable);

        @EntityGraph(attributePaths = "items")
        Optional<Order> findByOrderNumberAndUserId(
                        String orderNumber,
                        UUID userId);

        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @org.springframework.data.jpa.repository.EntityGraph(attributePaths = "items")
        @Query("""
                        SELECT o
                        FROM Order o
                        WHERE o.orderNumber = :orderNumber
                        """)
        Optional<Order> findByOrderNumberForUpdate(
                        @Param("orderNumber") String orderNumber);

        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @org.springframework.data.jpa.repository.EntityGraph(attributePaths = "items")
        @Query("""
                            SELECT o
                            FROM Order o
                            WHERE o.orderNumber = :orderNumber
                              AND o.user.id = :userId
                        """)
        Optional<Order> findByOrderNumberAndUserIdForUpdate(
                        @Param("orderNumber") String orderNumber,

                        @Param("userId") UUID userId);
}