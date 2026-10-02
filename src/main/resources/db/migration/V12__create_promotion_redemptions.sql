CREATE TABLE promotion_redemptions (
    id BINARY(16) NOT NULL,

    promotion_id BINARY(16) NOT NULL,
    order_id BINARY(16) NOT NULL,
    user_id BINARY(16) NOT NULL,

    promotion_code VARCHAR(64) NOT NULL,

    discount_type VARCHAR(30) NOT NULL,
    discount_value DECIMAL(12, 2) NOT NULL,
    discount_amount DECIMAL(12, 2) NOT NULL,

    status VARCHAR(20) NOT NULL,

    reserved_at TIMESTAMP(6) NOT NULL,
    redeemed_at TIMESTAMP(6) NULL,
    released_at TIMESTAMP(6) NULL,

    created_at TIMESTAMP(6)
        NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6),

    updated_at TIMESTAMP(6)
        NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    CONSTRAINT uk_promotion_redemptions_order
        UNIQUE (order_id),

    CONSTRAINT chk_promotion_redemption_status
        CHECK (
            status IN (
                'RESERVED',
                'REDEEMED',
                'RELEASED'
            )
        ),

    CONSTRAINT chk_promotion_redemption_discount_type
        CHECK (
            discount_type IN (
                'PERCENTAGE',
                'FIXED_AMOUNT'
            )
        ),

    CONSTRAINT chk_promotion_redemption_discount_value
        CHECK (
            discount_value > 0
        ),

    CONSTRAINT chk_promotion_redemption_discount_amount
        CHECK (
            discount_amount >= 0
        ),

    CONSTRAINT fk_promotion_redemptions_promotion
        FOREIGN KEY (promotion_id)
        REFERENCES promotions(id),

    CONSTRAINT fk_promotion_redemptions_order
        FOREIGN KEY (order_id)
        REFERENCES orders(id),

    CONSTRAINT fk_promotion_redemptions_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
);

CREATE INDEX idx_promotion_redemptions_promotion_status
    ON promotion_redemptions(
        promotion_id,
        status
    );

CREATE INDEX idx_promotion_redemptions_customer
    ON promotion_redemptions(
        promotion_id,
        user_id,
        status
    );