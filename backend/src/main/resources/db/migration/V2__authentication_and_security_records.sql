ALTER TABLE user_accounts
    ADD COLUMN credential_version INT NOT NULL DEFAULT 0,
    ADD COLUMN suspended_at DATETIME(6) NULL,
    ADD COLUMN suspension_reason VARCHAR(500) NULL;

CREATE TABLE otp_challenges (
    id BINARY(16) NOT NULL,
    phone_number VARCHAR(24) NOT NULL,
    purpose VARCHAR(32) NOT NULL,
    otp_hash VARCHAR(64) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    resend_after DATETIME(6) NOT NULL,
    attempt_count INT NOT NULL DEFAULT 0,
    consumed_at DATETIME(6) NULL,
    CONSTRAINT pk_otp_challenges PRIMARY KEY (id),
    INDEX idx_otp_challenges_phone_purpose_created (phone_number, purpose, created_at),
    INDEX idx_otp_challenges_expiry (expires_at)
) ENGINE=InnoDB;

CREATE TABLE otp_verification_grants (
    id BINARY(16) NOT NULL,
    grant_hash VARCHAR(64) NOT NULL,
    phone_number VARCHAR(24) NOT NULL,
    purpose VARCHAR(32) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    consumed_at DATETIME(6) NULL,
    CONSTRAINT pk_otp_verification_grants PRIMARY KEY (id),
    CONSTRAINT uk_otp_grants_hash UNIQUE (grant_hash),
    INDEX idx_otp_grants_expiry (expires_at)
) ENGINE=InnoDB;

CREATE TABLE security_rate_limit_events (
    id BINARY(16) NOT NULL,
    category VARCHAR(24) NOT NULL,
    key_hash VARCHAR(64) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_security_rate_limit_events PRIMARY KEY (id),
    INDEX idx_rate_limit_category_key_time (category, key_hash, created_at)
) ENGINE=InnoDB;

CREATE TABLE account_status_events (
    id BINARY(16) NOT NULL,
    user_id BINARY(16) NOT NULL,
    actor_user_id BINARY(16) NOT NULL,
    previous_status VARCHAR(16) NOT NULL,
    new_status VARCHAR(16) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_account_status_events PRIMARY KEY (id),
    CONSTRAINT fk_account_status_events_user
        FOREIGN KEY (user_id) REFERENCES user_accounts (id),
    CONSTRAINT fk_account_status_events_actor
        FOREIGN KEY (actor_user_id) REFERENCES user_accounts (id),
    INDEX idx_account_status_events_user_time (user_id, created_at)
) ENGINE=InnoDB;
