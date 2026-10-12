CREATE TABLE admin_audit_events (
    id BINARY(16) NOT NULL,

    actor_email VARCHAR(255) NOT NULL,

    action VARCHAR(100) NOT NULL,

    resource_type VARCHAR(100) NOT NULL,

    resource_id VARCHAR(100) NULL,

    details VARCHAR(1000) NULL,

    request_id VARCHAR(100) NULL,

    created_at TIMESTAMP(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id)
);

CREATE INDEX idx_admin_audit_actor_created
    ON admin_audit_events(actor_email, created_at);

CREATE INDEX idx_admin_audit_resource
    ON admin_audit_events(resource_type, resource_id);

CREATE INDEX idx_admin_audit_created_at
    ON admin_audit_events(created_at);