package com.shopco.review.repository;

import com.shopco.order.domain.Order;
import com.shopco.order.domain.OrderStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface ReviewPurchaseRepository
        extends Repository<Order, UUID> {

    @Query("""
            select distinct o
            from Order o
            join o.items i
            join i.variant v
            where o.user.id = :userId
              and o.status = :status
              and v.product.id = :productId
            order by o.createdAt desc
            """)
    List<Order> findOrdersContainingProduct(
            @Param("userId")
            UUID userId,

            @Param("productId")
            UUID productId,

            @Param("status")
            OrderStatus status,

            Pageable pageable
    );
}