UPDATE job_applications
SET status = 'PENDING'
WHERE status = 'SUBMITTED';

ALTER TABLE job_applications
    ADD COLUMN status_changed_at DATETIME(6) NULL AFTER status;

UPDATE job_applications
SET status_changed_at = updated_at
WHERE status_changed_at IS NULL;

ALTER TABLE job_applications
    MODIFY COLUMN status_changed_at DATETIME(6) NOT NULL,
    ADD CONSTRAINT chk_job_applications_status
        CHECK (status IN ('PENDING', 'SHORTLISTED', 'ACCEPTED', 'REJECTED', 'WITHDRAWN')),
    ADD INDEX idx_job_applications_job_status_created (job_id, status, created_at),
    ADD INDEX idx_job_applications_worker_status_created (worker_user_id, status, created_at);

CREATE TABLE job_application_status_history (
    id BINARY(16) NOT NULL,
    application_id BINARY(16) NOT NULL,
    previous_status VARCHAR(24) NULL,
    new_status VARCHAR(24) NOT NULL,
    actor_user_id BINARY(16) NOT NULL,
    actor_role VARCHAR(16) NOT NULL,
    changed_at DATETIME(6) NOT NULL,
    note VARCHAR(500) NULL,
    CONSTRAINT pk_job_application_status_history PRIMARY KEY (id),
    CONSTRAINT fk_job_application_status_history_application
        FOREIGN KEY (application_id) REFERENCES job_applications (id) ON DELETE CASCADE,
    CONSTRAINT fk_job_application_status_history_actor
        FOREIGN KEY (actor_user_id) REFERENCES user_accounts (id) ON DELETE RESTRICT,
    CONSTRAINT chk_job_application_status_history_new
        CHECK (new_status IN ('PENDING', 'SHORTLISTED', 'ACCEPTED', 'REJECTED', 'WITHDRAWN')),
    CONSTRAINT chk_job_application_status_history_previous
        CHECK (previous_status IS NULL OR previous_status IN ('PENDING', 'SHORTLISTED', 'ACCEPTED', 'REJECTED', 'WITHDRAWN')),
    CONSTRAINT chk_job_application_status_history_actor_role
        CHECK (actor_role IN ('WORKER', 'EMPLOYER', 'SYSTEM')),
    INDEX idx_job_application_history_application_changed (application_id, changed_at),
    INDEX idx_job_application_history_actor_changed (actor_user_id, changed_at)
) ENGINE=InnoDB;

INSERT INTO job_application_status_history
    (id, application_id, previous_status, new_status, actor_user_id, actor_role, changed_at, note)
SELECT UUID_TO_BIN(UUID()), id, NULL, status, worker_user_id, 'SYSTEM', status_changed_at,
       'Existing application status imported during migration'
FROM job_applications;

\n