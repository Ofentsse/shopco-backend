package com.shopco.review.domain;

import com.shopco.catalog.domain.Product;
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
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "product_reviews")
public class ProductReview {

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
            name = "product_id",
            nullable = false
    )
    private Product product;

    @ManyToOne(
            fetch = FetchType.LAZY,
            optional = false
    )
    @JoinColumn(
            name = "user_id",
            nullable = false
    )
    private User user;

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
            nullable = false
    )
    private int rating;

    @Column(
            length = 150
    )
    private String title;

    @Column(
            length = 2000
    )
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(
            nullable = false,
            length = 30
    )
    private ReviewStatus status;

    @Column(
            name = "verified_purchase",
            nullable = false
    )
    private boolean verifiedPurchase;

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

    protected ProductReview() {
    }

    public ProductReview(
            Product product,
            User user,
            Order order,
            int rating,
            String title,
            String body
    ) {

        if (product == null) {
            throw new IllegalArgumentException(
                    "Product is required."
            );
        }

        if (user == null) {
            throw new IllegalArgumentException(
                    "User is required."
            );
        }

        if (order == null) {
            throw new IllegalArgumentException(
                    "Order is required."
            );
        }

        validateRating(rating);

        this.product = product;
        this.user = user;
        this.order = order;

        this.rating = rating;

        this.title =
                normalizeNullable(
                        title
                );

        this.body =
                normalizeNullable(
                        body
                );

        this.status =
                ReviewStatus.PUBLISHED;

        /*
         * Only the backend creates this entity
         * after validating the purchase.
         */
        this.verifiedPurchase = true;
    }

    public void update(
            int rating,
            String title,
            String body
    ) {

        validateRating(rating);

        this.rating = rating;

        this.title =
                normalizeNullable(
                        title
                );

        this.body =
                normalizeNullable(
                        body
                );
    }

    public void publish() {
        status =
                ReviewStatus.PUBLISHED;
    }

    public void hide() {
        status =
                ReviewStatus.HIDDEN;
    }

    @PrePersist
    void onCreate() {

        Instant now =
                Instant.now();

        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {

        updatedAt =
                Instant.now();
    }

    private void validateRating(
            int rating
    ) {

        if (rating < 1
                || rating > 5) {

            throw new IllegalArgumentException(
                    "Rating must be between 1 and 5."
            );
        }
    }

    private String normalizeNullable(
            String value
    ) {

        if (value == null
                || value.isBlank()) {

            return null;
        }

        return value.trim();
    }

    public UUID getId() {
        return id;
    }

    public Product getProduct() {
        return product;
    }

    public User getUser() {
        return user;
    }

    public Order getOrder() {
        return order;
    }

    public int getRating() {
        return rating;
    }

    public String getTitle() {
        return title;
    }

    public String getBody() {
        return body;
    }

    public ReviewStatus getStatus() {
        return status;
    }

    public boolean isVerifiedPurchase() {
        return verifiedPurchase;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}