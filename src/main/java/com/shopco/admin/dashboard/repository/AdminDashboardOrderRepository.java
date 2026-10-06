package com.shopco.admin.dashboard.repository;

import com.shopco.order.domain.Order;
import com.shopco.order.domain.OrderStatus;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.UUID;

public interface AdminDashboardOrderRepository
        extends Repository<Order, UUID> {

    @Query("""
            select count(o.id)
            from Order o
            """)
    long countAllOrders();

    @Query("""
            select count(o.id)
            from Order o
            where o.status = :status
            """)
    long countByOrderStatus(
            @Param("status")
            OrderStatus status
    );

    @Query("""
            select sum(o.totalAmount)
            from Order o
            where o.status = :status
            """)
    BigDecimal sumTotalAmountByStatus(
            @Param("status")
            OrderStatus status
    );
}
