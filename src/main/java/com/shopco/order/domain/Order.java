package com.shopco.order.domain;

import com.shopco.user.domain.User;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "orders")
public class Order {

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
            name = "user_id",
            nullable = false
    )
    private User user;

    @Column(
            name = "order_number",
            nullable = false,
            unique = true,
            length = 40
    )
    private String orderNumber;

    @Enumerated(EnumType.STRING)
    @Column(
            nullable = false,
            length = 40
    )
    private OrderStatus status;

    @Column(
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal subtotal;

    @Column(
            name = "shipping_fee",
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal shippingFee;

    @Column(
            name = "total_amount",
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal totalAmount;

    @Column(
            nullable = false,
            length = 3
    )
    private String currency;

    @Column(
            name = "delivery_first_name",
            nullable = false,
            length = 100
    )
    private String deliveryFirstName;

    @Column(
            name = "delivery_last_name",
            nullable = false,
            length = 100
    )
    private String deliveryLastName;

    @Column(
            name = "delivery_phone",
            nullable = false,
            length = 30
    )
    private String deliveryPhone;

    @Column(
            name = "delivery_address_line1",
            nullable = false,
            length = 255
    )
    private String deliveryAddressLine1;

    @Column(
            name = "delivery_address_line2",
            length = 255
    )
    private String deliveryAddressLine2;

    @Column(
            name = "delivery_city",
            nullable = false,
            length = 100
    )
    private String deliveryCity;

    @Column(
            name = "delivery_province",
            nullable = false,
            length = 100
    )
    private String deliveryProvince;

    @Column(
            name = "delivery_postal_code",
            nullable = false,
            length = 20
    )
    private String deliveryPostalCode;

    @Column(
            name = "delivery_country",
            nullable = false,
            length = 100
    )
    private String deliveryCountry;

    @Column(
            name = "idempotency_key",
            nullable = false,
            length = 100
    )
    private String idempotencyKey;

    @OneToMany(
            mappedBy = "order",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<OrderItem> items =
            new ArrayList<>();

    @Column(
            name = "created_at",
            nullable = false,
            updatable = false
    )
    private Instant createdAt;

    @Column(
            name = "updated_at",
            nullable = false
    )
    private Instant updatedAt;

    protected Order() {
    }

    public Order(
            User user,
            String orderNumber,
            BigDecimal subtotal,
            BigDecimal shippingFee,
            String currency,
            String deliveryFirstName,
            String deliveryLastName,
            String deliveryPhone,
            String deliveryAddressLine1,
            String deliveryAddressLine2,
            String deliveryCity,
            String deliveryProvince,
            String deliveryPostalCode,
            String deliveryCountry,
            String idempotencyKey
    ) {
        this.user = user;
        this.orderNumber = orderNumber;
        this.status = OrderStatus.PENDING_PAYMENT;

        this.subtotal = subtotal;
        this.shippingFee = shippingFee;
        this.totalAmount =
                subtotal.add(shippingFee);

        this.currency = currency;

        this.deliveryFirstName =
                deliveryFirstName;

        this.deliveryLastName =
                deliveryLastName;

        this.deliveryPhone =
                deliveryPhone;

        this.deliveryAddressLine1 =
                deliveryAddressLine1;

        this.deliveryAddressLine2 =
                deliveryAddressLine2;

        this.deliveryCity =
                deliveryCity;

        this.deliveryProvince =
                deliveryProvince;

        this.deliveryPostalCode =
                deliveryPostalCode;

        this.deliveryCountry =
                deliveryCountry;

        this.idempotencyKey =
                idempotencyKey;
    }

    public void addItem(OrderItem item) {
        items.add(item);
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();

        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public BigDecimal getShippingFee() {
        return shippingFee;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public String getCurrency() {
        return currency;
    }

    public List<OrderItem> getItems() {
        return items;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public User getUser() {
        return user;
    }

    public String getDeliveryFirstName() {
        return deliveryFirstName;
    }

    public String getDeliveryLastName() {
        return deliveryLastName;
    }

    public String getDeliveryPhone() {
        return deliveryPhone;
    }

    public String getDeliveryAddressLine1() {
        return deliveryAddressLine1;
    }

    public String getDeliveryAddressLine2() {
        return deliveryAddressLine2;
    }

    public String getDeliveryCity() {
        return deliveryCity;
    }

    public String getDeliveryProvince() {
        return deliveryProvince;
    }

    public String getDeliveryPostalCode() {
        return deliveryPostalCode;
    }

    public String getDeliveryCountry() {
        return deliveryCountry;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void markPaid() {

        if (status != OrderStatus.PENDING_PAYMENT) {
                throw new IllegalStateException(
                        "Only pending-payment orders can be marked as paid."
                );
        }

        status = OrderStatus.PAID;
    }

    public void markPaymentFailed() {

        if (status != OrderStatus.PENDING_PAYMENT) {
                throw new IllegalStateException(
                        "Only pending-payment orders can fail payment."
                );
        }

        status = OrderStatus.PAYMENT_FAILED;
    }

    public void cancel() {

        if (status != OrderStatus.PENDING_PAYMENT) {
                throw new IllegalStateException(
                        "Only pending-payment orders can be cancelled."
                );
        }

        status = OrderStatus.CANCELLED;
    }
}