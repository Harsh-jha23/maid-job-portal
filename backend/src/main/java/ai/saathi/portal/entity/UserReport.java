package ai.saathi.portal.entity;

import java.time.Instant;
import java.util.UUID;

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

@Entity
@Table(name = "user_reports", indexes = {
        @Index(name = "idx_user_reports_status_created", columnList = "status,created_at"),
        @Index(name = "idx_user_reports_job_status", columnList = "target_job_id,status"),
        @Index(name = "idx_user_reports_user_status", columnList = "target_user_id,status")
})
public class UserReport {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", columnDefinition = "BINARY(16)", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reporter_user_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_user_reports_reporter"))
    private UserAccount reporter;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_job_id", foreignKey = @ForeignKey(name = "fk_user_reports_job"))
    private JobPosting targetJob;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_user_id", foreignKey = @ForeignKey(name = "fk_user_reports_target_user"))
    private UserAccount targetUser;

    @Column(name = "category", nullable = false, length = 60)
    private String category;

    @Column(name = "description", nullable = false, length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ReportStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resolved_by_user_id", foreignKey = @ForeignKey(name = "fk_user_reports_resolver"))
    private UserAccount resolvedBy;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "resolution_reason", length = 1000)
    private String resolutionReason;

    protected UserReport() {
    }

    public static UserReport create(
            UserAccount reporter, JobPosting job, UserAccount target, String category, String description) {
        UserReport report = new UserReport();
        report.reporter = reporter;
        report.targetJob = job;
        report.targetUser = target;
        report.category = category;
        report.description = description;
        report.status = ReportStatus.OPEN;
        report.createdAt = Instant.now();
        report.updatedAt = report.createdAt;
        return report;
    }

    public void resolve(UserAccount admin, ReportStatus status, String reason, Instant now) {
        this.status = status;
        this.resolvedBy = admin;
        this.resolvedAt = now;
        this.resolutionReason = reason;
        this.updatedAt = now;
    }

    public void markInReview(Instant now) {
        this.status = ReportStatus.IN_REVIEW;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UserAccount getReporter() { return reporter; }
    public JobPosting getTargetJob() { return targetJob; }
    public UserAccount getTargetUser() { return targetUser; }
    public String getCategory() { return category; }
    public String getDescription() { return description; }
    public ReportStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public UserAccount getResolvedBy() { return resolvedBy; }
    public Instant getResolvedAt() { return resolvedAt; }
    public String getResolutionReason() { return resolutionReason; }
}
