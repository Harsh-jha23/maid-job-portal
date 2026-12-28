package ai.saathi.portal.entity;

import java.util.UUID;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "job_applications",
        uniqueConstraints = @UniqueConstraint(name = "uk_job_applications_job_worker", columnNames = {"job_id", "worker_user_id"}),
        indexes = {
                @Index(name = "idx_job_applications_job_created", columnList = "job_id,created_at"),
                @Index(name = "idx_job_applications_worker_created", columnList = "worker_user_id,created_at")
        })
public class JobApplication extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", columnDefinition = "BINARY(16)", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_id", nullable = false, foreignKey = @ForeignKey(name = "fk_job_applications_job"))
    private JobPosting job;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "worker_user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_job_applications_worker"))
    private UserAccount worker;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private JobApplicationStatus status = JobApplicationStatus.PENDING;

    @Column(name = "status_changed_at", nullable = false)
    private Instant statusChangedAt;

    protected JobApplication() {
    }

    public static JobApplication create(JobPosting job, UserAccount worker) {
        JobApplication application = new JobApplication();
        application.job = job;
        application.worker = worker;
        application.status = JobApplicationStatus.PENDING;
        application.statusChangedAt = Instant.now();
        return application;
    }

    public void changeStatus(JobApplicationStatus status, Instant changedAt) {
        this.status = status;
        this.statusChangedAt = changedAt;
    }

    public UUID getId() { return id; }
    public JobPosting getJob() { return job; }
    public UserAccount getWorker() { return worker; }
    public JobApplicationStatus getStatus() { return status; }
    public Instant getStatusChangedAt() { return statusChangedAt; }
}
