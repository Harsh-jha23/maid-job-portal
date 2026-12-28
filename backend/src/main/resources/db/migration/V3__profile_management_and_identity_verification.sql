ALTER TABLE worker_profiles
    ADD COLUMN gender VARCHAR(32),
    ADD COLUMN state VARCHAR(100),
    ADD COLUMN postal_code VARCHAR(12),
    ADD COLUMN experience_summary VARCHAR(2000),
    ADD COLUMN experience_years DECIMAL(4, 1),
    ADD COLUMN expected_salary DECIMAL(12, 2),
    ADD COLUMN payment_frequency VARCHAR(16),
    ADD COLUMN working_hours VARCHAR(100),
    ADD COLUMN availability VARCHAR(32),
    ADD COLUMN visibility VARCHAR(32) NOT NULL DEFAULT 'PRIVATE',
    ADD COLUMN verification_status VARCHAR(24) NOT NULL DEFAULT 'NOT_SUBMITTED',
    ADD COLUMN photo_object_key VARCHAR(200),
    ADD COLUMN photo_content_type VARCHAR(32);

ALTER TABLE employer_profiles
    ADD COLUMN email VARCHAR(254),
    ADD COLUMN residential_address VARCHAR(300),
    ADD COLUMN state VARCHAR(100),
    ADD COLUMN postal_code VARCHAR(12),
    ADD COLUMN property_type VARCHAR(32),
    ADD COLUMN visibility VARCHAR(32) NOT NULL DEFAULT 'PRIVATE',
    ADD COLUMN verification_status VARCHAR(24) NOT NULL DEFAULT 'NOT_SUBMITTED';

CREATE TABLE worker_profile_attributes (
    id BINARY(16) NOT NULL,
    profile_id BINARY(16) NOT NULL,
    attribute_type VARCHAR(24) NOT NULL,
    value VARCHAR(100) NOT NULL,
    CONSTRAINT pk_worker_profile_attributes PRIMARY KEY (id),
    CONSTRAINT fk_worker_profile_attributes_profile
        FOREIGN KEY (profile_id) REFERENCES worker_profiles (id) ON DELETE CASCADE,
    INDEX idx_worker_profile_attributes_profile_type (profile_id, attribute_type)
) ENGINE=InnoDB;

CREATE TABLE worker_preferred_locations (
    id BINARY(16) NOT NULL,
    profile_id BINARY(16) NOT NULL,
    city VARCHAR(80) NOT NULL,
    locality VARCHAR(100),
    state VARCHAR(100),
    postal_code VARCHAR(12),
    CONSTRAINT pk_worker_preferred_locations PRIMARY KEY (id),
    CONSTRAINT fk_worker_preferred_locations_profile
        FOREIGN KEY (profile_id) REFERENCES worker_profiles (id) ON DELETE CASCADE,
    INDEX idx_worker_preferred_locations_city (city)
) ENGINE=InnoDB;

CREATE TABLE identity_verification_requests (
    id BINARY(16) NOT NULL,
    user_id BINARY(16) NOT NULL,
    status VARCHAR(24) NOT NULL,
    purpose VARCHAR(500) NOT NULL,
    consented_at DATETIME(6) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    decided_at DATETIME(6),
    decided_by_user_id BINARY(16),
    decision_reason VARCHAR(1000),
    CONSTRAINT pk_identity_verification_requests PRIMARY KEY (id),
    CONSTRAINT fk_identity_requests_user
        FOREIGN KEY (user_id) REFERENCES user_accounts (id) ON DELETE CASCADE,
    CONSTRAINT fk_identity_requests_decided_by
        FOREIGN KEY (decided_by_user_id) REFERENCES user_accounts (id),
    INDEX idx_identity_requests_status_created (status, created_at),
    INDEX idx_identity_requests_user_created (user_id, created_at)
) ENGINE=InnoDB;

CREATE TABLE verification_evidence (
    id BINARY(16) NOT NULL,
    verification_request_id BINARY(16) NOT NULL,
    object_key VARCHAR(200) NOT NULL,
    content_type VARCHAR(100) NOT NULL,
    file_size BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    deleted_at DATETIME(6),
    CONSTRAINT pk_verification_evidence PRIMARY KEY (id),
    CONSTRAINT uk_verification_evidence_object_key UNIQUE (object_key),
    CONSTRAINT fk_verification_evidence_request
        FOREIGN KEY (verification_request_id) REFERENCES identity_verification_requests (id) ON DELETE CASCADE,
    INDEX idx_verification_evidence_request (verification_request_id)
) ENGINE=InnoDB;

CREATE TABLE private_file_access_grants (
    id BINARY(16) NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    object_key VARCHAR(200) NOT NULL,
    content_type VARCHAR(100) NOT NULL,
    download_name VARCHAR(120) NOT NULL,
    inline_allowed BOOLEAN NOT NULL DEFAULT FALSE,
    access_reason VARCHAR(500) NOT NULL,
    created_by_user_id BINARY(16) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    consumed_at DATETIME(6),
    CONSTRAINT pk_private_file_access_grants PRIMARY KEY (id),
    CONSTRAINT uk_private_file_access_grants_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_private_file_grants_user
        FOREIGN KEY (created_by_user_id) REFERENCES user_accounts (id) ON DELETE CASCADE,
    INDEX idx_private_file_grants_expiry (expires_at)
) ENGINE=InnoDB;
