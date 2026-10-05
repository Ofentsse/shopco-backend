CREATE TABLE product_reviews (
    id BINARY(16) NOT NULL,

    product_id BINARY(16) NOT NULL,
    user_id BINARY(16) NOT NULL,
    order_id BINARY(16) NOT NULL,

    rating TINYINT NOT NULL,

    title VARCHAR(150) NULL,
    body VARCHAR(2000) NULL,

    status VARCHAR(30) NOT NULL
        DEFAULT 'PUBLISHED',

    verified_purchase BOOLEAN NOT NULL
        DEFAULT TRUE,

    created_at TIMESTAMP(6)
        NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6),

    updated_at TIMESTAMP(6)
        NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    CONSTRAINT uk_product_reviews_user_product
        UNIQUE (user_id, product_id),

    CONSTRAINT fk_product_reviews_product
        FOREIGN KEY (product_id)
        REFERENCES products(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_product_reviews_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_product_reviews_order
        FOREIGN KEY (order_id)
        REFERENCES orders(id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_product_reviews_rating
        CHECK (
            rating BETWEEN 1 AND 5
        ),

    CONSTRAINT chk_product_reviews_status
        CHECK (
            status IN (
                'PUBLISHED',
                'HIDDEN'
            )
        )
);

CREATE INDEX idx_product_reviews_product_status
    ON product_reviews(
        product_id,
        status
    );

CREATE INDEX idx_product_reviews_user
    ON product_reviews(user_id);

CREATE INDEX idx_product_reviews_created_at
    ON product_reviews(created_at);