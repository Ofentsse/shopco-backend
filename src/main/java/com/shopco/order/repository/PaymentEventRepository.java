package com.shopco.order.repository;

import com.shopco.order.domain.PaymentEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PaymentEventRepository
        extends JpaRepository<PaymentEvent, UUID> {

    Optional<PaymentEvent>
    findByProviderAndProviderEventId(
            String provider,
            String providerEventId
    );
}