package com.shopco.promotion.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Entity
@Table(name = "promotions")
public class Promotion {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(
            name = "id",
            nullable = false,
            updatable = false
    )
    private UUID id;

    @Column(
            name = "code",
            nullable = false,
            length = 64,
            unique = true
    )
    private String code;

    @Column(
            name = "name",
            nullable = false,
            length = 120
    )
    private String name;

    @Column(
            name = "description",
            length = 500
    )
    private String description;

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
            name = "currency",
            nullable = false,
            length = 3
    )
    private String currency;

    @Column(
            name = "minimum_order_amount",
            precision = 12,
            scale = 2
    )
    private BigDecimal minimumOrderAmount;

    @Column(
            name = "maximum_discount_amount",
            precision = 12,
            scale = 2
    )
    private BigDecimal maximumDiscountAmount;

    @Column(name = "starts_at")
    private Instant startsAt;

    @Column(name = "ends_at")
    private Instant endsAt;

    @Column(name = "max_total_uses")
    private Integer maxTotalUses;

    @Column(name = "max_uses_per_customer")
    private Integer maxUsesPerCustomer;

    @Column(
            name = "active",
            nullable = false
    )
    private boolean active;

    @Version
    @Column(
            name = "version",
            nullable = false
    )
    private long version;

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

    protected Promotion() {
        /*
         * Required by JPA.
         */
    }

    public Promotion(
            String code,
            String name,
            String description,
            DiscountType discountType,
            BigDecimal discountValue,
            BigDecimal minimumOrderAmount,
            BigDecimal maximumDiscountAmount,
            Instant startsAt,
            Instant endsAt,
            Integer maxTotalUses,
            Integer maxUsesPerCustomer,
            boolean active
    ) {

        this.code = normalizeCode(code);
        this.name = requireText(name, "Promotion name");
        this.description = normalizeOptionalText(description);

        this.discountType =
                requireDiscountType(discountType);

        this.discountValue =
                requirePositiveAmount(
                        discountValue,
                        "Discount value"
                );

        validatePercentage(
                this.discountType,
                this.discountValue
        );

        this.currency = "ZAR";

        this.minimumOrderAmount =
                requireNonNegativeAmount(
                        minimumOrderAmount,
                        "Minimum order amount"
                );

        this.maximumDiscountAmount =
                requireNonNegativeAmount(
                        maximumDiscountAmount,
                        "Maximum discount amount"
                );

        validateDateWindow(
                startsAt,
                endsAt
        );

        this.startsAt = startsAt;
        this.endsAt = endsAt;

        this.maxTotalUses =
                requirePositiveInteger(
                        maxTotalUses,
                        "Maximum total uses"
                );

        this.maxUsesPerCustomer =
                requirePositiveInteger(
                        maxUsesPerCustomer,
                        "Maximum uses per customer"
                );

        this.active = active;
    }

    public UUID getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public DiscountType getDiscountType() {
        return discountType;
    }

    public BigDecimal getDiscountValue() {
        return discountValue;
    }

    public String getCurrency() {
        return currency;
    }

    public BigDecimal getMinimumOrderAmount() {
        return minimumOrderAmount;
    }

    public BigDecimal getMaximumDiscountAmount() {
        return maximumDiscountAmount;
    }

    public Instant getStartsAt() {
        return startsAt;
    }

    public Instant getEndsAt() {
        return endsAt;
    }

    public Integer getMaxTotalUses() {
        return maxTotalUses;
    }

    public Integer getMaxUsesPerCustomer() {
        return maxUsesPerCustomer;
    }

    public boolean isActive() {
        return active;
    }

    public long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void activate() {
        this.active = true;
    }

    public void deactivate() {
        this.active = false;
    }

    public void updateDetails(
            String name,
            String description,
            BigDecimal minimumOrderAmount,
            BigDecimal maximumDiscountAmount,
            Instant startsAt,
            Instant endsAt,
            Integer maxTotalUses,
            Integer maxUsesPerCustomer
    ) {

        this.name =
                requireText(
                        name,
                        "Promotion name"
                );

        this.description =
                normalizeOptionalText(
                        description
                );

        this.minimumOrderAmount =
                requireNonNegativeAmount(
                        minimumOrderAmount,
                        "Minimum order amount"
                );

        this.maximumDiscountAmount =
                requireNonNegativeAmount(
                        maximumDiscountAmount,
                        "Maximum discount amount"
                );

        validateDateWindow(
                startsAt,
                endsAt
        );

        this.startsAt = startsAt;
        this.endsAt = endsAt;

        this.maxTotalUses =
                requirePositiveInteger(
                        maxTotalUses,
                        "Maximum total uses"
                );

        this.maxUsesPerCustomer =
                requirePositiveInteger(
                        maxUsesPerCustomer,
                        "Maximum uses per customer"
                );
    }

    public boolean isCurrentlyActive(
            Instant now
    ) {

        if (!active) {
            return false;
        }

        if (startsAt != null
                && now.isBefore(startsAt)) {
            return false;
        }

        if (endsAt != null
                && !now.isBefore(endsAt)) {
            return false;
        }

        return true;
    }

    @PrePersist
    void prePersist() {

        Instant now =
                Instant.now();

        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void preUpdate() {

        updatedAt =
                Instant.now();
    }

    private String normalizeCode(
            String value
    ) {

        String normalized =
                requireText(
                        value,
                        "Promotion code"
                )
                        .trim()
                        .toUpperCase(
                                Locale.ROOT
                        );

        if (normalized.length() > 64) {

            throw new IllegalArgumentException(
                    "Promotion code must not exceed 64 characters."
            );
        }

        return normalized;
    }

    private String requireText(
            String value,
            String fieldName
    ) {

        if (value == null
                || value.isBlank()) {

            throw new IllegalArgumentException(
                    fieldName
                            + " must not be blank."
            );
        }

        return value.trim();
    }

    private String normalizeOptionalText(
            String value
    ) {

        if (value == null
                || value.isBlank()) {

            return null;
        }

        return value.trim();
    }

    private DiscountType requireDiscountType(
            DiscountType value
    ) {

        if (value == null) {

            throw new IllegalArgumentException(
                    "Discount type is required."
            );
        }

        return value;
    }

    private BigDecimal requirePositiveAmount(
            BigDecimal value,
            String fieldName
    ) {

        if (value == null
                || value.compareTo(
                        BigDecimal.ZERO
                ) <= 0) {

            throw new IllegalArgumentException(
                    fieldName
                            + " must be greater than zero."
            );
        }

        return value;
    }

    private BigDecimal requireNonNegativeAmount(
            BigDecimal value,
            String fieldName
    ) {

        if (value == null) {
            return null;
        }

        if (value.compareTo(
                BigDecimal.ZERO
        ) < 0) {

            throw new IllegalArgumentException(
                    fieldName
                            + " must not be negative."
            );
        }

        return value;
    }

    private Integer requirePositiveInteger(
            Integer value,
            String fieldName
    ) {

        if (value == null) {
            return null;
        }

        if (value <= 0) {

            throw new IllegalArgumentException(
                    fieldName
                            + " must be greater than zero."
            );
        }

        return value;
    }

    private void validatePercentage(
            DiscountType type,
            BigDecimal value
    ) {

        if (type == DiscountType.PERCENTAGE
                && value.compareTo(
                        BigDecimal.valueOf(100)
                ) > 0) {

            throw new IllegalArgumentException(
                    "Percentage discount cannot exceed 100%."
            );
        }
    }

    private void validateDateWindow(
            Instant startsAt,
            Instant endsAt
    ) {

        if (startsAt != null
                && endsAt != null
                && !endsAt.isAfter(startsAt)) {

            throw new IllegalArgumentException(
                    "Promotion end date must be after its start date."
            );
        }
    }
}