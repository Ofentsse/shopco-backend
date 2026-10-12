package com.shopco.admin.dashboard.repository;

import com.shopco.order.domain.Order;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.UUID;

public interface AdminDashboardOrderRepository
        extends Repository<Order, UUID> {

    @Query(
            value = """
                    SELECT COUNT(*)
                    FROM orders
                    """,
            nativeQuery = true
    )
    long countAllOrders();

    @Query(
            value = """
                    SELECT COUNT(*)
                    FROM orders
                    WHERE status = :status
                    """,
            nativeQuery = true
    )
    long countByStatus(
            @Param("status")
            String status
    );

    @Query(
            value = """
                    SELECT COALESCE(
                        SUM(total_amount),
                        0
                    )
                    FROM orders
                    WHERE status = :status
                    """,
            nativeQuery = true
    )
    BigDecimal sumTotalAmountByStatus(
            @Param("status")
            String status
    );
}