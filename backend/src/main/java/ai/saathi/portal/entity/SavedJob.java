package ai.saathi.portal.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
@Table(name = "saved_jobs",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_saved_jobs_worker_job", columnNames = {"worker_user_id", "job_id"}),
        indexes = {
                @Index(name = "idx_saved_jobs_worker_created", columnList = "worker_user_id,created_at"),
                @Index(name = "idx_saved_jobs_job", columnList = "job_id")
        })
public class SavedJob extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", columnDefinition = "BINARY(16)", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "worker_user_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_saved_jobs_worker"))
    private UserAccount worker;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_saved_jobs_job"))
    private JobPosting job;

    protected SavedJob() {
    }

    public static SavedJob create(UserAccount worker, JobPosting job) {
        SavedJob savedJob = new SavedJob();
        savedJob.worker = worker;
        savedJob.job = job;
        return savedJob;
    }

    public UUID getId() { return id; }
    public JobPosting getJob() { return job; }
}
