CREATE TABLE orders (
    id BINARY(16) NOT NULL,

    user_id BINARY(16) NOT NULL,

    order_number VARCHAR(40) NOT NULL,
    status VARCHAR(40) NOT NULL,

    subtotal DECIMAL(12, 2) NOT NULL,
    shipping_fee DECIMAL(12, 2) NOT NULL,
    total_amount DECIMAL(12, 2) NOT NULL,
    currency CHAR(3) NOT NULL,

    delivery_first_name VARCHAR(100) NOT NULL,
    delivery_last_name VARCHAR(100) NOT NULL,
    delivery_phone VARCHAR(30) NOT NULL,

    delivery_address_line1 VARCHAR(255) NOT NULL,
    delivery_address_line2 VARCHAR(255) NULL,
    delivery_city VARCHAR(100) NOT NULL,
    delivery_province VARCHAR(100) NOT NULL,
    delivery_postal_code VARCHAR(20) NOT NULL,
    delivery_country VARCHAR(100) NOT NULL,

    idempotency_key VARCHAR(100) NOT NULL,

    created_at TIMESTAMP(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6),

    updated_at TIMESTAMP(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    CONSTRAINT uk_orders_order_number
        UNIQUE (order_number),

    CONSTRAINT uk_orders_user_idempotency
        UNIQUE (user_id, idempotency_key),

    CONSTRAINT fk_orders_user
        FOREIGN KEY (user_id)
        REFERENCES users (id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_orders_subtotal
        CHECK (subtotal >= 0),

    CONSTRAINT chk_orders_shipping_fee
        CHECK (shipping_fee >= 0),

    CONSTRAINT chk_orders_total
        CHECK (total_amount >= 0)
);


CREATE TABLE order_items (
    id BINARY(16) NOT NULL,

    order_id BINARY(16) NOT NULL,
    variant_id BINARY(16) NOT NULL,

    product_name VARCHAR(200) NOT NULL,
    product_slug VARCHAR(220) NOT NULL,

    sku VARCHAR(100) NOT NULL,

    colour VARCHAR(80) NULL,
    size VARCHAR(50) NULL,

    quantity INT NOT NULL,

    unit_price DECIMAL(12, 2) NOT NULL,
    line_total DECIMAL(12, 2) NOT NULL,

    created_at TIMESTAMP(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    CONSTRAINT fk_order_items_order
        FOREIGN KEY (order_id)
        REFERENCES orders (id)
        ON DELETE CASCADE,

    CONSTRAINT fk_order_items_variant
        FOREIGN KEY (variant_id)
        REFERENCES product_variants (id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_order_items_quantity
        CHECK (quantity > 0),

    CONSTRAINT chk_order_items_unit_price
        CHECK (unit_price >= 0),

    CONSTRAINT chk_order_items_line_total
        CHECK (line_total >= 0)
);


CREATE INDEX idx_orders_user
    ON orders (user_id);

CREATE INDEX idx_orders_status
    ON orders (status);

CREATE INDEX idx_orders_created_at
    ON orders (created_at);

CREATE INDEX idx_order_items_order
    ON order_items (order_id);

CREATE INDEX idx_order_items_variant
    ON order_items (variant_id);