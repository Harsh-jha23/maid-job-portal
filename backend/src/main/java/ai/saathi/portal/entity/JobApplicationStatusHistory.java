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
@Table(name = "job_application_status_history", indexes = {
        @Index(name = "idx_job_application_history_application_changed", columnList = "application_id,changed_at"),
        @Index(name = "idx_job_application_history_actor_changed", columnList = "actor_user_id,changed_at")
})
public class JobApplicationStatusHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", columnDefinition = "BINARY(16)", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_job_application_status_history_application"))
    private JobApplication application;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", length = 24)
    private JobApplicationStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, length = 24)
    private JobApplicationStatus newStatus;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "actor_user_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_job_application_status_history_actor"))
    private UserAccount actor;

    @Column(name = "actor_role", nullable = false, length = 16)
    private String actorRole;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;

    @Column(name = "note", length = 500)
    private String note;

    protected JobApplicationStatusHistory() {
    }

    public static JobApplicationStatusHistory create(
            JobApplication application,
            JobApplicationStatus previousStatus,
            JobApplicationStatus newStatus,
            UserAccount actor,
            String actorRole,
            Instant changedAt,
            String note) {
        JobApplicationStatusHistory history = new JobApplicationStatusHistory();
        history.application = application;
        history.previousStatus = previousStatus;
        history.newStatus = newStatus;
        history.actor = actor;
        history.actorRole = actorRole;
        history.changedAt = changedAt;
        history.note = note;
        return history;
    }

    public UUID getId() { return id; }
    public JobApplicationStatus getPreviousStatus() { return previousStatus; }
    public JobApplicationStatus getNewStatus() { return newStatus; }
    public String getActorRole() { return actorRole; }
    public Instant getChangedAt() { return changedAt; }
    public String getNote() { return note; }
}
