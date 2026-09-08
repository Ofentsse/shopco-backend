CREATE TABLE database_metadata (
    id BIGINT NOT NULL AUTO_INCREMENT,
    application_name VARCHAR(100) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id)
);

INSERT INTO database_metadata (application_name)
VALUES ('shopco-backend');