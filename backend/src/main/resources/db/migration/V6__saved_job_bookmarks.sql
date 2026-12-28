CREATE TABLE saved_jobs (
    id BINARY(16) NOT NULL,
    worker_user_id BINARY(16) NOT NULL,
    job_id BINARY(16) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_saved_jobs PRIMARY KEY (id),
    CONSTRAINT uk_saved_jobs_worker_job UNIQUE (worker_user_id, job_id),
    CONSTRAINT fk_saved_jobs_worker FOREIGN KEY (worker_user_id)
        REFERENCES user_accounts (id) ON DELETE CASCADE,
    CONSTRAINT fk_saved_jobs_job FOREIGN KEY (job_id)
        REFERENCES jobs (id) ON DELETE CASCADE,
    INDEX idx_saved_jobs_worker_created (worker_user_id, created_at),
    INDEX idx_saved_jobs_job (job_id)
) ENGINE=InnoDB;
