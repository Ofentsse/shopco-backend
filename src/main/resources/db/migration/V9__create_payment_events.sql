CREATE TABLE payment_events (
    id BINARY(16) NOT NULL,

    order_id BINARY(16) NOT NULL,

    provider VARCHAR(50) NOT NULL,
    provider_event_id VARCHAR(150) NOT NULL,

    event_type VARCHAR(50) NOT NULL,

    amount DECIMAL(12, 2) NULL,
    currency CHAR(3) NULL,

    created_at TIMESTAMP(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    CONSTRAINT uk_payment_events_provider_event
        UNIQUE (provider, provider_event_id),

    CONSTRAINT fk_payment_events_order
        FOREIGN KEY (order_id)
        REFERENCES orders (id)
        ON DELETE RESTRICT
);

CREATE INDEX idx_payment_events_order
    ON payment_events (order_id);

CREATE INDEX idx_payment_events_created_at
    ON payment_events (created_at);