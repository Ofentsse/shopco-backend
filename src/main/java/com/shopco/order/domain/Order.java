package com.shopco.order.domain;

import com.shopco.user.domain.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Entity
@Table(name = "orders")
public class Order {

        @Id
        @GeneratedValue(strategy = GenerationType.UUID)
        @Column(nullable = false, updatable = false, columnDefinition = "BINARY(16)")
        private UUID id;

        @ManyToOne(fetch = FetchType.LAZY, optional = false)
        @JoinColumn(name = "user_id", nullable = false)
        private User user;

        @Column(name = "order_number", nullable = false, unique = true, length = 40)
        private String orderNumber;

        @Enumerated(EnumType.STRING)
        @Column(nullable = false, length = 40)
        private OrderStatus status;

        @Column(nullable = false, precision = 12, scale = 2)
        private BigDecimal subtotal;

        @Column(name = "shipping_fee", nullable = false, precision = 12, scale = 2)
        private BigDecimal shippingFee;

        @Column(name = "promotion_code", length = 64)
        private String promotionCode;

        @Column(name = "discount_amount", nullable = false, precision = 12, scale = 2)
        private BigDecimal discountAmount;

        @Column(name = "total_amount", nullable = false, precision = 12, scale = 2)
        private BigDecimal totalAmount;

        @Column(nullable = false, length = 3)
        private String currency;

        @Column(name = "delivery_first_name", nullable = false, length = 100)
        private String deliveryFirstName;

        @Column(name = "delivery_last_name", nullable = false, length = 100)
        private String deliveryLastName;

        @Column(name = "delivery_phone", nullable = false, length = 30)
        private String deliveryPhone;

        @Column(name = "delivery_address_line1", nullable = false, length = 255)
        private String deliveryAddressLine1;

        @Column(name = "delivery_address_line2", length = 255)
        private String deliveryAddressLine2;

        @Column(name = "delivery_city", nullable = false, length = 100)
        private String deliveryCity;

        @Column(name = "delivery_province", nullable = false, length = 100)
        private String deliveryProvince;

        @Column(name = "delivery_postal_code", nullable = false, length = 20)
        private String deliveryPostalCode;

        @Column(name = "delivery_country", nullable = false, length = 100)
        private String deliveryCountry;

        @Column(name = "idempotency_key", nullable = false, length = 100)
        private String idempotencyKey;

        @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
        private List<OrderItem> items = new ArrayList<>();

        @Column(name = "created_at", nullable = false, updatable = false)
        private Instant createdAt;

        @Column(name = "updated_at", nullable = false)
        private Instant updatedAt;

        protected Order() {
        }

        /*
         * Backwards-compatible constructor.
         *
         * Existing code that creates orders without
         * promotions can continue using this constructor.
         */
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
                        String idempotencyKey) {

                this(
                                user,
                                orderNumber,
                                subtotal,
                                shippingFee,
                                null,
                                BigDecimal.ZERO,
                                currency,
                                deliveryFirstName,
                                deliveryLastName,
                                deliveryPhone,
                                deliveryAddressLine1,
                                deliveryAddressLine2,
                                deliveryCity,
                                deliveryProvince,
                                deliveryPostalCode,
                                deliveryCountry,
                                idempotencyKey);
        }

        /*
         * Promotion-aware constructor.
         */
        public Order(
                        User user,
                        String orderNumber,
                        BigDecimal subtotal,
                        BigDecimal shippingFee,
                        String promotionCode,
                        BigDecimal discountAmount,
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
                        String idempotencyKey) {

                if (user == null) {
                        throw new IllegalArgumentException(
                                        "Order user is required.");
                }

                if (orderNumber == null
                                || orderNumber.isBlank()) {

                        throw new IllegalArgumentException(
                                        "Order number is required.");
                }

                if (subtotal == null
                                || subtotal.signum() < 0) {

                        throw new IllegalArgumentException(
                                        "Order subtotal must not be negative.");
                }

                if (shippingFee == null
                                || shippingFee.signum() < 0) {

                        throw new IllegalArgumentException(
                                        "Shipping fee must not be negative.");
                }

                BigDecimal normalizedDiscount = discountAmount == null
                                ? BigDecimal.ZERO
                                : discountAmount;

                if (normalizedDiscount.signum() < 0) {

                        throw new IllegalArgumentException(
                                        "Discount amount must not be negative.");
                }

                if (normalizedDiscount.compareTo(
                                subtotal) > 0) {

                        throw new IllegalArgumentException(
                                        "Discount amount cannot exceed subtotal.");
                }

                if (currency == null
                                || currency.isBlank()) {

                        throw new IllegalArgumentException(
                                        "Currency is required.");
                }

                this.user = user;

                this.orderNumber = orderNumber.trim();

                this.status = OrderStatus.PENDING_PAYMENT;

                this.subtotal = subtotal;

                this.shippingFee = shippingFee;

                this.promotionCode = normalizePromotionCode(
                                promotionCode);

                this.discountAmount = normalizedDiscount;

                /*
                 * Order total is always calculated
                 * by the backend.
                 *
                 * total =
                 * subtotal
                 * - discount
                 * + shipping
                 */
                this.totalAmount = subtotal
                                .subtract(
                                                normalizedDiscount)
                                .add(
                                                shippingFee);

                this.currency = currency
                                .trim()
                                .toUpperCase(
                                                Locale.ROOT);

                this.deliveryFirstName = deliveryFirstName;

                this.deliveryLastName = deliveryLastName;

                this.deliveryPhone = deliveryPhone;

                this.deliveryAddressLine1 = deliveryAddressLine1;

                this.deliveryAddressLine2 = deliveryAddressLine2;

                this.deliveryCity = deliveryCity;

                this.deliveryProvince = deliveryProvince;

                this.deliveryPostalCode = deliveryPostalCode;

                this.deliveryCountry = deliveryCountry;

                this.idempotencyKey = idempotencyKey;
        }

        public void addItem(
                        OrderItem item) {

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

        public User getUser() {
                return user;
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

        public String getPromotionCode() {
                return promotionCode;
        }

        public BigDecimal getDiscountAmount() {
                return discountAmount;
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

        public Instant getCreatedAt() {
                return createdAt;
        }

        public Instant getUpdatedAt() {
                return updatedAt;
        }

        public void markPaid() {

                if (status != OrderStatus.PENDING_PAYMENT) {

                        throw new IllegalStateException(
                                        "Only pending-payment orders can be marked as paid.");
                }

                status = OrderStatus.PAID;
        }

        public void markPaymentFailed() {

                if (status != OrderStatus.PENDING_PAYMENT) {

                        throw new IllegalStateException(
                                        "Only pending-payment orders can fail payment.");
                }

                status = OrderStatus.PAYMENT_FAILED;
        }

        public void cancel() {

                if (status != OrderStatus.PENDING_PAYMENT) {

                        throw new IllegalStateException(
                                        "Only pending-payment orders can be cancelled.");
                }

                status = OrderStatus.CANCELLED;
        }

        private String normalizePromotionCode(
                        String value) {

                if (value == null
                                || value.isBlank()) {

                        return null;
                }

                return value
                                .trim()
                                .toUpperCase(
                                                Locale.ROOT);
        }
}