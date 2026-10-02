CREATE TABLE payment_attempts (
    id BINARY(16) NOT NULL,

    order_id BINARY(16) NOT NULL,

    provider VARCHAR(50) NOT NULL,
    reference VARCHAR(100) NOT NULL,

    access_code VARCHAR(150) NOT NULL,
    authorization_url VARCHAR(1000) NOT NULL,

    created_at TIMESTAMP(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    CONSTRAINT uk_payment_attempt_order_provider
        UNIQUE (order_id, provider),

    CONSTRAINT uk_payment_attempt_provider_reference
        UNIQUE (provider, reference),

    CONSTRAINT fk_payment_attempt_order
        FOREIGN KEY (order_id)
        REFERENCES orders (id)
        ON DELETE RESTRICT
);

CREATE INDEX idx_payment_attempt_order
    ON payment_attempts (order_id);

CREATE INDEX idx_payment_attempt_reference
    ON payment_attempts (reference);