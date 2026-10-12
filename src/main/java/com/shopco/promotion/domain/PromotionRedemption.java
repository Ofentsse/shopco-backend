package com.shopco.promotion.domain;

import com.shopco.order.domain.Order;
import com.shopco.user.domain.User;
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
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "promotion_redemptions")
public class PromotionRedemption {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(
            name = "id",
            nullable = false,
            updatable = false
    )
    private UUID id;

    @ManyToOne(
            fetch = FetchType.LAZY,
            optional = false
    )
    @JoinColumn(
            name = "promotion_id",
            nullable = false
    )
    private Promotion promotion;

    @OneToOne(
            fetch = FetchType.LAZY,
            optional = false
    )
    @JoinColumn(
            name = "order_id",
            nullable = false,
            unique = true
    )
    private Order order;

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
            name = "promotion_code",
            nullable = false,
            length = 64
    )
    private String promotionCode;

    @Enumerated(EnumType.STRING)
    @Column(
            name = "discount_type",
            nullable = false,
            length = 30
    )
    private DiscountType discountType;

    @Column(
            name = "discount_value",
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal discountValue;

    @Column(
            name = "discount_amount",
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal discountAmount;

    @Enumerated(EnumType.STRING)
    @Column(
            name = "status",
            nullable = false,
            length = 20
    )
    private PromotionRedemptionStatus status;

    @Column(
            name = "reserved_at",
            nullable = false
    )
    private Instant reservedAt;

    @Column(name = "redeemed_at")
    private Instant redeemedAt;

    @Column(name = "released_at")
    private Instant releasedAt;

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

    protected PromotionRedemption() {
    }

    public PromotionRedemption(
            Promotion promotion,
            Order order,
            User user,
            BigDecimal discountAmount
    ) {

        if (promotion == null) {
            throw new IllegalArgumentException(
                    "Promotion is required."
            );
        }

        if (order == null) {
            throw new IllegalArgumentException(
                    "Order is required."
            );
        }

        if (user == null) {
            throw new IllegalArgumentException(
                    "User is required."
            );
        }

        if (discountAmount == null
                || discountAmount.signum() < 0) {

            throw new IllegalArgumentException(
                    "Discount amount must not be negative."
            );
        }

        this.promotion = promotion;
        this.order = order;
        this.user = user;

        /*
         * Snapshot the promotion terms.
         *
         * These values must not change if an admin
         * later edits or deactivates the promotion.
         */
        this.promotionCode =
                promotion.getCode();

        this.discountType =
                promotion.getDiscountType();

        this.discountValue =
                promotion.getDiscountValue();

        this.discountAmount =
                discountAmount;

        this.status =
                PromotionRedemptionStatus.RESERVED;

        this.reservedAt =
                Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public Promotion getPromotion() {
        return promotion;
    }

    public Order getOrder() {
        return order;
    }

    public User getUser() {
        return user;
    }

    public String getPromotionCode() {
        return promotionCode;
    }

    public DiscountType getDiscountType() {
        return discountType;
    }

    public BigDecimal getDiscountValue() {
        return discountValue;
    }

    public BigDecimal getDiscountAmount() {
        return discountAmount;
    }

    public PromotionRedemptionStatus getStatus() {
        return status;
    }

    public Instant getReservedAt() {
        return reservedAt;
    }

    public Instant getRedeemedAt() {
        return redeemedAt;
    }

    public Instant getReleasedAt() {
        return releasedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void redeem() {

        if (status == PromotionRedemptionStatus.REDEEMED) {
            return;
        }

        if (status != PromotionRedemptionStatus.RESERVED) {

            throw new IllegalStateException(
                    "Only a reserved promotion can be redeemed."
            );
        }

        status =
                PromotionRedemptionStatus.REDEEMED;

        redeemedAt =
                Instant.now();
    }

    public void release() {

        if (status == PromotionRedemptionStatus.RELEASED) {
            return;
        }

        if (status != PromotionRedemptionStatus.RESERVED) {

            throw new IllegalStateException(
                    "Only a reserved promotion can be released."
            );
        }

        status =
                PromotionRedemptionStatus.RELEASED;

        releasedAt =
                Instant.now();
    }

    @PrePersist
    void prePersist() {

        Instant now =
                Instant.now();

        createdAt = now;
        updatedAt = now;

        if (reservedAt == null) {
            reservedAt = now;
        }
    }

    @PreUpdate
    void preUpdate() {

        updatedAt =
                Instant.now();
    }
}