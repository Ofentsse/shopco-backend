CREATE TABLE promotions (
    id BINARY(16) NOT NULL,

    code VARCHAR(64) NOT NULL,
    name VARCHAR(120) NOT NULL,
    description VARCHAR(500) NULL,

    discount_type VARCHAR(30) NOT NULL,
    discount_value DECIMAL(12, 2) NOT NULL,

    currency CHAR(3) NOT NULL DEFAULT 'ZAR',

    minimum_order_amount DECIMAL(12, 2) NULL,
    maximum_discount_amount DECIMAL(12, 2) NULL,

    starts_at TIMESTAMP(6) NULL,
    ends_at TIMESTAMP(6) NULL,

    max_total_uses INT NULL,
    max_uses_per_customer INT NULL,

    active BOOLEAN NOT NULL DEFAULT TRUE,

    version BIGINT NOT NULL DEFAULT 0,

    created_at TIMESTAMP(6)
        NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6),

    updated_at TIMESTAMP(6)
        NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    CONSTRAINT uk_promotions_code
        UNIQUE (code),

    CONSTRAINT chk_promotions_discount_type
        CHECK (
            discount_type IN (
                'PERCENTAGE',
                'FIXED_AMOUNT'
            )
        ),

    CONSTRAINT chk_promotions_discount_value
        CHECK (
            discount_value > 0
        ),

    CONSTRAINT chk_promotions_percentage
        CHECK (
            discount_type <> 'PERCENTAGE'
            OR discount_value <= 100
        ),

    CONSTRAINT chk_promotions_minimum_order
        CHECK (
            minimum_order_amount IS NULL
            OR minimum_order_amount >= 0
        ),

    CONSTRAINT chk_promotions_maximum_discount
        CHECK (
            maximum_discount_amount IS NULL
            OR maximum_discount_amount >= 0
        ),

    CONSTRAINT chk_promotions_total_uses
        CHECK (
            max_total_uses IS NULL
            OR max_total_uses > 0
        ),

    CONSTRAINT chk_promotions_customer_uses
        CHECK (
            max_uses_per_customer IS NULL
            OR max_uses_per_customer > 0
        ),

    CONSTRAINT chk_promotions_date_window
        CHECK (
            starts_at IS NULL
            OR ends_at IS NULL
            OR ends_at > starts_at
        )
);

CREATE INDEX idx_promotions_active
    ON promotions(active);

CREATE INDEX idx_promotions_active_window
    ON promotions(
        active,
        starts_at,
        ends_at
    );