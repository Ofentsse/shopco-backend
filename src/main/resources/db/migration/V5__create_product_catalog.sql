CREATE TABLE categories (
    id BINARY(16) NOT NULL,

    name VARCHAR(100) NOT NULL,
    slug VARCHAR(120) NOT NULL,
    description VARCHAR(500) NULL,

    active BOOLEAN NOT NULL DEFAULT TRUE,

    created_at TIMESTAMP(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6),

    updated_at TIMESTAMP(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    CONSTRAINT uk_categories_name
        UNIQUE (name),

    CONSTRAINT uk_categories_slug
        UNIQUE (slug)
);


CREATE TABLE products (
    id BINARY(16) NOT NULL,

    name VARCHAR(200) NOT NULL,
    slug VARCHAR(220) NOT NULL,

    description TEXT NULL,

    base_price DECIMAL(12, 2) NOT NULL,

    currency CHAR(3) NOT NULL DEFAULT 'ZAR',

    active BOOLEAN NOT NULL DEFAULT TRUE,

    created_at TIMESTAMP(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6),

    updated_at TIMESTAMP(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    CONSTRAINT uk_products_slug
        UNIQUE (slug),

    CONSTRAINT chk_products_base_price
        CHECK (base_price >= 0)
);


CREATE TABLE product_categories (
    product_id BINARY(16) NOT NULL,
    category_id BINARY(16) NOT NULL,

    PRIMARY KEY (product_id, category_id),

    CONSTRAINT fk_product_categories_product
        FOREIGN KEY (product_id)
        REFERENCES products (id)
        ON DELETE CASCADE,

    CONSTRAINT fk_product_categories_category
        FOREIGN KEY (category_id)
        REFERENCES categories (id)
        ON DELETE CASCADE
);


CREATE TABLE product_variants (
    id BINARY(16) NOT NULL,

    product_id BINARY(16) NOT NULL,

    sku VARCHAR(100) NOT NULL,

    colour VARCHAR(80) NULL,
    size VARCHAR(50) NULL,

    price DECIMAL(12, 2) NULL,

    active BOOLEAN NOT NULL DEFAULT TRUE,

    created_at TIMESTAMP(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6),

    updated_at TIMESTAMP(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    CONSTRAINT uk_product_variants_sku
        UNIQUE (sku),

    CONSTRAINT fk_product_variants_product
        FOREIGN KEY (product_id)
        REFERENCES products (id)
        ON DELETE CASCADE,

    CONSTRAINT chk_product_variants_price
        CHECK (
            price IS NULL
            OR price >= 0
        )
);


CREATE TABLE product_images (
    id BINARY(16) NOT NULL,

    product_id BINARY(16) NOT NULL,

    image_url VARCHAR(1000) NOT NULL,
    alt_text VARCHAR(255) NULL,

    sort_order INT NOT NULL DEFAULT 0,

    primary_image BOOLEAN NOT NULL DEFAULT FALSE,

    created_at TIMESTAMP(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    CONSTRAINT fk_product_images_product
        FOREIGN KEY (product_id)
        REFERENCES products (id)
        ON DELETE CASCADE
);


CREATE INDEX idx_products_active
    ON products (active);

CREATE INDEX idx_products_name
    ON products (name);

CREATE INDEX idx_product_variants_product
    ON product_variants (product_id);

CREATE INDEX idx_product_categories_category
    ON product_categories (category_id);

CREATE INDEX idx_product_images_product
    ON product_images (product_id);