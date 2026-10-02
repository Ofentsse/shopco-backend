package com.shopco.payment.domain;

import com.shopco.order.domain.Order;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "payment_attempts",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_payment_attempt_order_provider",
                        columnNames = {
                                "order_id",
                                "provider"
                        }
                ),
                @UniqueConstraint(
                        name = "uk_payment_attempt_provider_reference",
                        columnNames = {
                                "provider",
                                "reference"
                        }
                )
        }
)
public class PaymentAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(
            nullable = false,
            updatable = false,
            columnDefinition = "BINARY(16)"
    )
    private UUID id;

    @ManyToOne(
            fetch = FetchType.LAZY,
            optional = false
    )
    @JoinColumn(
            name = "order_id",
            nullable = false
    )
    private Order order;

    @Column(
            nullable = false,
            length = 50
    )
    private String provider;

    @Column(
            nullable = false,
            length = 100
    )
    private String reference;

    @Column(
            name = "access_code",
            nullable = false,
            length = 150
    )
    private String accessCode;

    @Column(
            name = "authorization_url",
            nullable = false,
            length = 1000
    )
    private String authorizationUrl;

    @Column(
            name = "created_at",
            nullable = false,
            updatable = false
    )
    private Instant createdAt;

    protected PaymentAttempt() {
    }

    public PaymentAttempt(
            Order order,
            String provider,
            String reference,
            String accessCode,
            String authorizationUrl
    ) {
        this.order = order;
        this.provider = provider;
        this.reference = reference;
        this.accessCode = accessCode;
        this.authorizationUrl =
                authorizationUrl;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public Order getOrder() {
        return order;
    }

    public String getProvider() {
        return provider;
    }

    public String getReference() {
        return reference;
    }

    public String getAccessCode() {
        return accessCode;
    }

    public String getAuthorizationUrl() {
        return authorizationUrl;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}