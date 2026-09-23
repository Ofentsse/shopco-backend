CREATE TABLE carts (
    id BINARY(16) NOT NULL,
    user_id BINARY(16) NOT NULL,

    created_at TIMESTAMP(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6),

    updated_at TIMESTAMP(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    CONSTRAINT uk_carts_user
        UNIQUE (user_id),

    CONSTRAINT fk_carts_user
        FOREIGN KEY (user_id)
        REFERENCES users (id)
        ON DELETE CASCADE
);


CREATE TABLE cart_items (
    id BINARY(16) NOT NULL,

    cart_id BINARY(16) NOT NULL,
    variant_id BINARY(16) NOT NULL,

    quantity INT NOT NULL,

    created_at TIMESTAMP(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6),

    updated_at TIMESTAMP(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    CONSTRAINT uk_cart_items_variant
        UNIQUE (cart_id, variant_id),

    CONSTRAINT fk_cart_items_cart
        FOREIGN KEY (cart_id)
        REFERENCES carts (id)
        ON DELETE CASCADE,

    CONSTRAINT fk_cart_items_variant
        FOREIGN KEY (variant_id)
        REFERENCES product_variants (id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_cart_items_quantity
        CHECK (quantity > 0)
);


CREATE INDEX idx_cart_items_cart
    ON cart_items (cart_id);

CREATE INDEX idx_cart_items_variant
    ON cart_items (variant_id);