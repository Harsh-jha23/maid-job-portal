package ai.saathi.portal.entity;

import java.time.Instant;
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

@Entity
@Table(name = "job_moderation_events",
        indexes = @Index(name = "idx_job_moderation_job_time", columnList = "job_id,created_at"))
public class JobModerationEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", columnDefinition = "BINARY(16)", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_id", nullable = false, foreignKey = @ForeignKey(name = "fk_job_moderation_job"))
    private JobPosting job;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "admin_user_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_job_moderation_admin"))
    private UserAccount administrator;

    @Column(name = "action_type", nullable = false, length = 32)
    private String actionType;

    @Column(name = "reason", nullable = false, length = 1000)
    private String reason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected JobModerationEvent() {
    }

    public static JobModerationEvent create(
            JobPosting job, UserAccount administrator, String actionType, String reason) {
        JobModerationEvent event = new JobModerationEvent();
        event.job = job;
        event.administrator = administrator;
        event.actionType = actionType;
        event.reason = reason;
        event.createdAt = Instant.now();
        return event;
    }

    public UUID getId() { return id; }
    public JobPosting getJob() { return job; }
    public UserAccount getAdministrator() { return administrator; }
    public String getActionType() { return actionType; }
    public String getReason() { return reason; }
    public Instant getCreatedAt() { return createdAt; }
}
