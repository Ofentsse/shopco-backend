package com.shopco.newsletter.domain;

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

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Entity
@Table(name = "newsletter_subscribers")
public class NewsletterSubscriber {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(
            nullable = false,
            updatable = false,
            columnDefinition = "BINARY(16)"
    )
    private UUID id;

    @Column(
            nullable = false,
            unique = true,
            length = 255
    )
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(
            nullable = false,
            length = 30
    )
    private NewsletterStatus status;

    @Enumerated(EnumType.STRING)
    @Column(
            nullable = false,
            length = 50
    )
    private NewsletterSource source;

    @Column(
            name = "subscribed_at",
            nullable = false
    )
    private Instant subscribedAt;

    @Column(
            name = "unsubscribed_at"
    )
    private Instant unsubscribedAt;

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

    protected NewsletterSubscriber() {
    }

    public NewsletterSubscriber(
            String email,
            NewsletterSource source
    ) {

        this.email =
                normalizeEmail(
                        email
                );

        this.source =
                source == null
                        ? NewsletterSource.WEBSITE
                        : source;

        this.status =
                NewsletterStatus.SUBSCRIBED;

        this.subscribedAt =
                Instant.now();

        this.unsubscribedAt =
                null;
    }

    public void subscribe(
            NewsletterSource source
    ) {

        if (status
                == NewsletterStatus.SUBSCRIBED) {

            return;
        }

        this.status =
                NewsletterStatus.SUBSCRIBED;

        this.source =
                source == null
                        ? NewsletterSource.WEBSITE
                        : source;

        this.subscribedAt =
                Instant.now();

        this.unsubscribedAt =
                null;
    }

    public void unsubscribe() {

        if (status
                == NewsletterStatus.UNSUBSCRIBED) {

            return;
        }

        this.status =
                NewsletterStatus.UNSUBSCRIBED;

        this.unsubscribedAt =
                Instant.now();
    }

    private String normalizeEmail(
            String email
    ) {

        if (email == null
                || email.isBlank()) {

            throw new IllegalArgumentException(
                    "Email is required."
            );
        }

        return email
                .trim()
                .toLowerCase(
                        Locale.ROOT
                );
    }

    @PrePersist
    void onCreate() {

        Instant now =
                Instant.now();

        createdAt = now;
        updatedAt = now;

        if (subscribedAt == null) {

            subscribedAt = now;
        }
    }

    @PreUpdate
    void onUpdate() {

        updatedAt =
                Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public NewsletterStatus getStatus() {
        return status;
    }

    public NewsletterSource getSource() {
        return source;
    }

    public Instant getSubscribedAt() {
        return subscribedAt;
    }

    public Instant getUnsubscribedAt() {
        return unsubscribedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}