package com.shopco.inventory.domain;

import com.shopco.catalog.domain.ProductVariant;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "inventory", uniqueConstraints = {
        @UniqueConstraint(name = "uk_inventory_variant", columnNames = "variant_id")
})
public class Inventory {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false, updatable = false, columnDefinition = "BINARY(16)")
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "variant_id", nullable = false)
    private ProductVariant variant;

    @Column(name = "quantity_on_hand", nullable = false)
    private int quantityOnHand;

    @Column(name = "quantity_reserved", nullable = false)
    private int quantityReserved;

    @Column(name = "reorder_level", nullable = false)
    private int reorderLevel;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Inventory() {
    }

    public Inventory(
            ProductVariant variant,
            int quantityOnHand,
            int reorderLevel) {
        this.variant = variant;
        this.quantityOnHand = quantityOnHand;
        this.quantityReserved = 0;
        this.reorderLevel = reorderLevel;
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

    public void setQuantityOnHand(
            int quantityOnHand) {
        if (quantityOnHand < quantityReserved) {
            throw new IllegalArgumentException(
                    "Stock cannot be lower than reserved quantity.");
        }

        this.quantityOnHand = quantityOnHand;
    }

    public void reserve(int quantity) {

        if (quantity <= 0) {
            throw new IllegalArgumentException(
                    "Reservation quantity must be greater than zero.");
        }

        if (quantity > getAvailableQuantity()) {
            throw new IllegalArgumentException(
                    "Insufficient available stock.");
        }

        quantityReserved += quantity;
    }

    public void release(int quantity) {

        if (quantity <= 0) {
            throw new IllegalArgumentException(
                    "Release quantity must be greater than zero.");
        }

        if (quantity > quantityReserved) {
            throw new IllegalArgumentException(
                    "Cannot release more stock than is reserved.");
        }

        quantityReserved -= quantity;
    }

    public void commitReservation(
            int quantity) {

        if (quantity <= 0) {
            throw new IllegalArgumentException(
                    "Committed quantity must be greater than zero.");
        }

        if (quantity > quantityReserved) {
            throw new IllegalArgumentException(
                    "Cannot commit more stock than is reserved.");
        }

        if (quantity > quantityOnHand) {
            throw new IllegalStateException(
                    "Reserved stock exceeds physical stock.");
        }

        quantityReserved -= quantity;
        quantityOnHand -= quantity;
    }

    public void setReorderLevel(
            int reorderLevel) {
        this.reorderLevel = reorderLevel;
    }

    public int getAvailableQuantity() {
        return quantityOnHand - quantityReserved;
    }

    public UUID getId() {
        return id;
    }

    public ProductVariant getVariant() {
        return variant;
    }

    public int getQuantityOnHand() {
        return quantityOnHand;
    }

    public int getQuantityReserved() {
        return quantityReserved;
    }

    public int getReorderLevel() {
        return reorderLevel;
    }

    public boolean isLowStock() {
        return getAvailableQuantity() <= reorderLevel;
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
}