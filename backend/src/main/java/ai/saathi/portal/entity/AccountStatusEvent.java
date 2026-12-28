package ai.saathi.portal.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "account_status_events")
public class AccountStatusEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", columnDefinition = "BINARY(16)", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(optional = false)
    @JoinColumn(
            name = "user_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_account_status_events_user"))
    private UserAccount userAccount;

    @ManyToOne(optional = false)
    @JoinColumn(
            name = "actor_user_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_account_status_events_actor"))
    private UserAccount actor;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", nullable = false, length = 16)
    private AccountStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, length = 16)
    private AccountStatus newStatus;

    @Column(name = "reason", nullable = false, length = 500)
    private String reason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected AccountStatusEvent() {
    }

    public static AccountStatusEvent create(
            UserAccount userAccount,
            UserAccount actor,
            AccountStatus previousStatus,
            AccountStatus newStatus,
            String reason) {
        AccountStatusEvent event = new AccountStatusEvent();
        event.userAccount = userAccount;
        event.actor = actor;
        event.previousStatus = previousStatus;
        event.newStatus = newStatus;
        event.reason = reason;
        event.createdAt = Instant.now();
        return event;
    }

    public UUID getId() { return id; }
    public UserAccount getUserAccount() { return userAccount; }
    public UserAccount getActor() { return actor; }
    public AccountStatus getPreviousStatus() { return previousStatus; }
    public AccountStatus getNewStatus() { return newStatus; }
    public String getReason() { return reason; }
    public Instant getCreatedAt() { return createdAt; }
}
