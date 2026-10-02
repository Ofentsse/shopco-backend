package com.shopco.order.domain;

import com.shopco.catalog.domain.ProductVariant;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "order_items")
public class OrderItem {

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

    @ManyToOne(
            fetch = FetchType.LAZY,
            optional = false
    )
    @JoinColumn(
            name = "variant_id",
            nullable = false
    )
    private ProductVariant variant;

    @Column(
            name = "product_name",
            nullable = false,
            length = 200
    )
    private String productName;

    @Column(
            name = "product_slug",
            nullable = false,
            length = 220
    )
    private String productSlug;

    @Column(
            nullable = false,
            length = 100
    )
    private String sku;

    @Column(length = 80)
    private String colour;

    @Column(length = 50)
    private String size;

    @Column(nullable = false)
    private int quantity;

    @Column(
            name = "unit_price",
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal unitPrice;

    @Column(
            name = "line_total",
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal lineTotal;

    @Column(
            name = "created_at",
            nullable = false,
            updatable = false
    )
    private Instant createdAt;

    protected OrderItem() {
    }

    public OrderItem(
            Order order,
            ProductVariant variant,
            String productName,
            String productSlug,
            String sku,
            String colour,
            String size,
            int quantity,
            BigDecimal unitPrice
    ) {
        this.order = order;
        this.variant = variant;

        this.productName = productName;
        this.productSlug = productSlug;

        this.sku = sku;
        this.colour = colour;
        this.size = size;

        this.quantity = quantity;
        this.unitPrice = unitPrice;

        this.lineTotal =
                unitPrice.multiply(
                        BigDecimal.valueOf(quantity)
                );
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getProductName() {
        return productName;
    }

    public String getSku() {
        return sku;
    }

    public String getColour() {
        return colour;
    }

    public String getSize() {
        return size;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public BigDecimal getLineTotal() {
        return lineTotal;
    }

    public String getProductSlug() {
        return productSlug;
    }

    public ProductVariant getVariant() {
        return variant;
    }
}