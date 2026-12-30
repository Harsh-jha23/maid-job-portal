CREATE TABLE admin_audit_events (
    id BINARY(16) NOT NULL,
    actor_user_id BINARY(16) NOT NULL,
    action_type VARCHAR(60) NOT NULL,
    resource_type VARCHAR(40) NOT NULL,
    resource_id VARCHAR(36),
    reason VARCHAR(1000) NOT NULL,
    occurred_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_admin_audit_events PRIMARY KEY (id),
    CONSTRAINT fk_admin_audit_events_actor FOREIGN KEY (actor_user_id)
        REFERENCES user_accounts (id),
    INDEX idx_admin_audit_actor_time (actor_user_id, occurred_at),
    INDEX idx_admin_audit_resource (resource_type, resource_id, occurred_at)
) ENGINE=InnoDB;

CREATE TABLE user_reports (
    id BINARY(16) NOT NULL,
    reporter_user_id BINARY(16) NOT NULL,
    target_job_id BINARY(16),
    target_user_id BINARY(16),
    category VARCHAR(60) NOT NULL,
    description VARCHAR(2000) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    resolved_by_user_id BINARY(16),
    resolved_at DATETIME(6),
    resolution_reason VARCHAR(1000),
    CONSTRAINT pk_user_reports PRIMARY KEY (id),
    CONSTRAINT fk_user_reports_reporter FOREIGN KEY (reporter_user_id)
        REFERENCES user_accounts (id),
    CONSTRAINT fk_user_reports_job FOREIGN KEY (target_job_id)
        REFERENCES jobs (id),
    CONSTRAINT fk_user_reports_target_user FOREIGN KEY (target_user_id)
        REFERENCES user_accounts (id),
    CONSTRAINT fk_user_reports_resolver FOREIGN KEY (resolved_by_user_id)
        REFERENCES user_accounts (id),
    CONSTRAINT chk_user_reports_one_target CHECK (
        (target_job_id IS NOT NULL AND target_user_id IS NULL)
        OR (target_job_id IS NULL AND target_user_id IS NOT NULL)
        OR (target_job_id IS NULL AND target_user_id IS NULL AND category = 'COMPLAINT')
    ),
    CONSTRAINT chk_user_reports_status CHECK (status IN ('OPEN', 'IN_REVIEW', 'RESOLVED', 'DISMISSED')),
    INDEX idx_user_reports_status_created (status, created_at),
    INDEX idx_user_reports_job_status (target_job_id, status),
    INDEX idx_user_reports_user_status (target_user_id, status)
) ENGINE=InnoDB;

CREATE TABLE job_moderation_events (
    id BINARY(16) NOT NULL,
    job_id BINARY(16) NOT NULL,
    admin_user_id BINARY(16) NOT NULL,
    action_type VARCHAR(32) NOT NULL,
    reason VARCHAR(1000) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_job_moderation_events PRIMARY KEY (id),
    CONSTRAINT fk_job_moderation_job FOREIGN KEY (job_id) REFERENCES jobs (id),
    CONSTRAINT fk_job_moderation_admin FOREIGN KEY (admin_user_id) REFERENCES user_accounts (id),
    INDEX idx_job_moderation_job_time (job_id, created_at)
) ENGINE=InnoDB;

ALTER TABLE jobs
    ADD CONSTRAINT chk_jobs_status
        CHECK (status IN ('DRAFT', 'ACTIVE', 'PAUSED', 'FILLED', 'ARCHIVED', 'REMOVED'));
