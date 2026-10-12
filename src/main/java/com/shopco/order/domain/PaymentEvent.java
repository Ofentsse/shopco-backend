package com.shopco.order.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "payment_events",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_payment_events_provider_event",
                        columnNames = {
                                "provider",
                                "provider_event_id"
                        }
                )
        }
)
public class PaymentEvent {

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
            name = "provider_event_id",
            nullable = false,
            length = 150
    )
    private String providerEventId;

    @Enumerated(EnumType.STRING)
    @Column(
            name = "event_type",
            nullable = false,
            length = 50
    )
    private PaymentEventType eventType;

    @Column(
            precision = 12,
            scale = 2
    )
    private BigDecimal amount;

    @Column(length = 3)
    private String currency;

    @Column(
            name = "created_at",
            nullable = false,
            updatable = false
    )
    private Instant createdAt;

    protected PaymentEvent() {
    }

    public PaymentEvent(
            Order order,
            String provider,
            String providerEventId,
            PaymentEventType eventType,
            BigDecimal amount,
            String currency
    ) {
        this.order = order;
        this.provider = provider;
        this.providerEventId = providerEventId;
        this.eventType = eventType;
        this.amount = amount;
        this.currency = currency;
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

    public String getProviderEventId() {
        return providerEventId;
    }

    public PaymentEventType getEventType() {
        return eventType;
    }
}