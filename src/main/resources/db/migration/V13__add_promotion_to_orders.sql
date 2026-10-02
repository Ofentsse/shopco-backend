ALTER TABLE orders
    ADD COLUMN promotion_code VARCHAR(64) NULL
        AFTER shipping_fee,

    ADD COLUMN discount_amount DECIMAL(12, 2)
        NOT NULL DEFAULT 0.00
        AFTER promotion_code;

ALTER TABLE orders
    ADD CONSTRAINT chk_orders_discount_amount
        CHECK (discount_amount >= 0),

    ADD CONSTRAINT chk_orders_discount_not_above_subtotal
        CHECK (discount_amount <= subtotal);