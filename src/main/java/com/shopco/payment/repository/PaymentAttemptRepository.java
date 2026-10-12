package com.shopco.payment.repository;

import com.shopco.payment.domain.PaymentAttempt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface PaymentAttemptRepository
        extends JpaRepository<PaymentAttempt, UUID> {

    @Query("""
        SELECT p
        FROM PaymentAttempt p
        JOIN FETCH p.order o
        WHERE o.id = :orderId
          AND p.provider = :provider
    """)
    Optional<PaymentAttempt>
    findByOrderIdAndProvider(
            @Param("orderId")
            UUID orderId,

            @Param("provider")
            String provider
    );

    @Query("""
        SELECT p
        FROM PaymentAttempt p
        JOIN FETCH p.order
        WHERE p.provider = :provider
          AND p.reference = :reference
    """)
    Optional<PaymentAttempt>
    findByProviderAndReference(
            @Param("provider")
            String provider,

            @Param("reference")
            String reference
    );
}