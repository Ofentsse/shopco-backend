package com.shopco.order.repository;

import com.shopco.order.domain.Order;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface OrderRepository
        extends JpaRepository<Order, UUID> {

    Optional<Order>
    findByUserIdAndIdempotencyKey(
            UUID userId,
            String idempotencyKey
    );
}