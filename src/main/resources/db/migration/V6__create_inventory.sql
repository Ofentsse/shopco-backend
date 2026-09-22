CREATE TABLE inventory (
    id BINARY(16) NOT NULL,

    variant_id BINARY(16) NOT NULL,

    quantity_on_hand INT NOT NULL DEFAULT 0,
    quantity_reserved INT NOT NULL DEFAULT 0,

    reorder_level INT NOT NULL DEFAULT 0,

    version BIGINT NOT NULL DEFAULT 0,

    created_at TIMESTAMP(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6),

    updated_at TIMESTAMP(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    CONSTRAINT uk_inventory_variant
        UNIQUE (variant_id),

    CONSTRAINT fk_inventory_variant
        FOREIGN KEY (variant_id)
        REFERENCES product_variants (id)
        ON DELETE CASCADE,

    CONSTRAINT chk_inventory_quantity_on_hand
        CHECK (quantity_on_hand >= 0),

    CONSTRAINT chk_inventory_quantity_reserved
        CHECK (quantity_reserved >= 0),

    CONSTRAINT chk_inventory_reorder_level
        CHECK (reorder_level >= 0),

    CONSTRAINT chk_inventory_reserved_not_above_stock
        CHECK (
            quantity_reserved <= quantity_on_hand
        )
);

CREATE INDEX idx_inventory_variant
    ON inventory (variant_id);