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
@Table(name = "admin_audit_events", indexes = {
        @Index(name = "idx_admin_audit_actor_time", columnList = "actor_user_id,occurred_at"),
        @Index(name = "idx_admin_audit_resource", columnList = "resource_type,resource_id,occurred_at")
})
public class AdminAuditEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", columnDefinition = "BINARY(16)", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "actor_user_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_admin_audit_events_actor"))
    private UserAccount actor;

    @Column(name = "action_type", nullable = false, length = 60)
    private String actionType;

    @Column(name = "resource_type", nullable = false, length = 40)
    private String resourceType;

    @Column(name = "resource_id", length = 36)
    private String resourceId;

    @Column(name = "reason", nullable = false, length = 1000)
    private String reason;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    protected AdminAuditEvent() {
    }

    public static AdminAuditEvent create(
            UserAccount actor, String actionType, String resourceType, String resourceId, String reason) {
        AdminAuditEvent event = new AdminAuditEvent();
        event.actor = actor;
        event.actionType = actionType;
        event.resourceType = resourceType;
        event.resourceId = resourceId;
        event.reason = reason;
        event.occurredAt = Instant.now();
        return event;
    }

    public UUID getId() { return id; }
    public UserAccount getActor() { return actor; }
    public String getActionType() { return actionType; }
    public String getResourceType() { return resourceType; }
    public String getResourceId() { return resourceId; }
    public String getReason() { return reason; }
    public Instant getOccurredAt() { return occurredAt; }
}
