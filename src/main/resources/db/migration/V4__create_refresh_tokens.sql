CREATE TABLE refresh_tokens (
    id BINARY(16) NOT NULL,

    user_id BINARY(16) NOT NULL,

    token_hash CHAR(64) NOT NULL,

    family_id BINARY(16) NOT NULL,

    expires_at TIMESTAMP(6) NOT NULL,

    revoked_at TIMESTAMP(6) NULL,

    replaced_by_token_hash CHAR(64) NULL,

    created_at TIMESTAMP(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    CONSTRAINT uk_refresh_tokens_token_hash
        UNIQUE (token_hash),

    CONSTRAINT fk_refresh_tokens_user
        FOREIGN KEY (user_id)
        REFERENCES users (id)
        ON DELETE CASCADE
);

CREATE INDEX idx_refresh_tokens_user_id
    ON refresh_tokens (user_id);

CREATE INDEX idx_refresh_tokens_family_id
    ON refresh_tokens (family_id);

CREATE INDEX idx_refresh_tokens_expires_at
    ON refresh_tokens (expires_at);