CREATE TABLE newsletter_subscribers (
    id BINARY(16) NOT NULL,

    email VARCHAR(255) NOT NULL,

    status VARCHAR(30) NOT NULL
        DEFAULT 'SUBSCRIBED',

    source VARCHAR(50) NOT NULL
        DEFAULT 'WEBSITE',

    subscribed_at TIMESTAMP(6) NOT NULL,

    unsubscribed_at TIMESTAMP(6) NULL,

    created_at TIMESTAMP(6)
        NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6),

    updated_at TIMESTAMP(6)
        NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    CONSTRAINT uk_newsletter_subscribers_email
        UNIQUE (email),

    CONSTRAINT chk_newsletter_subscriber_status
        CHECK (
            status IN (
                'SUBSCRIBED',
                'UNSUBSCRIBED'
            )
        )
);

CREATE INDEX idx_newsletter_subscribers_status
    ON newsletter_subscribers(status);

CREATE INDEX idx_newsletter_subscribers_created_at
    ON newsletter_subscribers(created_at);