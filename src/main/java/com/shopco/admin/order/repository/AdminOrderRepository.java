package com.shopco.admin.order.repository;

import com.shopco.order.domain.Order;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface AdminOrderRepository
        extends JpaRepository<Order, UUID> {

    Optional<Order> findByOrderNumber(
            String orderNumber
    );

    @Query(
            value = """
                    SELECT *
                    FROM orders
                    WHERE (
                        :status IS NULL
                        OR status = :status
                    )
                    ORDER BY created_at DESC
                    """,
            countQuery = """
                    SELECT COUNT(*)
                    FROM orders
                    WHERE (
                        :status IS NULL
                        OR status = :status
                    )
                    """,
            nativeQuery = true
    )
    Page<Order> findAllForAdmin(
            @Param("status")
            String status,

            Pageable pageable
    );
}