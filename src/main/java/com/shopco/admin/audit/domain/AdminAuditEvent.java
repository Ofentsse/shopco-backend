package com.shopco.admin.audit.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "admin_audit_events")
public class AdminAuditEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(
            nullable = false,
            updatable = false,
            columnDefinition = "BINARY(16)"
    )
    private UUID id;

    @Column(
            name = "actor_email",
            nullable = false,
            length = 255
    )
    private String actorEmail;

    @Column(
            nullable = false,
            length = 100
    )
    private String action;

    @Column(
            name = "resource_type",
            nullable = false,
            length = 100
    )
    private String resourceType;

    @Column(
            name = "resource_id",
            length = 100
    )
    private String resourceId;

    @Column(
            length = 1000
    )
    private String details;

    @Column(
            name = "request_id",
            length = 100
    )
    private String requestId;

    @Column(
            name = "created_at",
            nullable = false,
            updatable = false
    )
    private Instant createdAt;

    protected AdminAuditEvent() {
    }

    public AdminAuditEvent(
            String actorEmail,
            String action,
            String resourceType,
            String resourceId,
            String details,
            String requestId
    ) {

        this.actorEmail =
                requireText(
                        actorEmail,
                        "Actor email"
                );

        this.action =
                requireText(
                        action,
                        "Action"
                );

        this.resourceType =
                requireText(
                        resourceType,
                        "Resource type"
                );

        this.resourceId =
                normalize(
                        resourceId
                );

        this.details =
                normalize(
                        details
                );

        this.requestId =
                normalize(
                        requestId
                );
    }

    @PrePersist
    void onCreate() {

        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    private String requireText(
            String value,
            String field
    ) {

        if (value == null
                || value.isBlank()) {

            throw new IllegalArgumentException(
                    field + " is required."
            );
        }

        return value.trim();
    }

    private String normalize(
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

    public String getActorEmail() {
        return actorEmail;
    }

    public String getAction() {
        return action;
    }

    public String getResourceType() {
        return resourceType;
    }

    public String getResourceId() {
        return resourceId;
    }

    public String getDetails() {
        return details;
    }

    public String getRequestId() {
        return requestId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}