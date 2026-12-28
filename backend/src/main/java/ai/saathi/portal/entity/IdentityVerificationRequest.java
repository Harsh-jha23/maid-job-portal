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
@Table(
        name = "identity_verification_requests",
        indexes = {
                @Index(name = "idx_identity_requests_status_created", columnList = "status,created_at"),
                @Index(name = "idx_identity_requests_user_created", columnList = "user_id,created_at")
        })
public class IdentityVerificationRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", columnDefinition = "BINARY(16)", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "user_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_identity_requests_user"))
    private UserAccount userAccount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private VerificationStatus status;

    @Column(name = "purpose", nullable = false, length = 500)
    private String purpose;

    @Column(name = "consented_at", nullable = false)
    private Instant consentedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "decided_by_user_id",
            foreignKey = @ForeignKey(name = "fk_identity_requests_decided_by"))
    private UserAccount decidedBy;

    @Column(name = "decision_reason", length = 1000)
    private String decisionReason;

    protected IdentityVerificationRequest() {
    }

    public static IdentityVerificationRequest submit(UserAccount userAccount, String purpose, Instant now) {
        IdentityVerificationRequest request = new IdentityVerificationRequest();
        request.userAccount = userAccount;
        request.status = VerificationStatus.PENDING;
        request.purpose = purpose;
        request.consentedAt = now;
        request.createdAt = now;
        return request;
    }

    public void decide(UserAccount administrator, VerificationStatus status, String reason, Instant now) {
        this.status = status;
        this.decidedBy = administrator;
        this.decisionReason = reason;
        this.decidedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UserAccount getUserAccount() {
        return userAccount;
    }

    public VerificationStatus getStatus() {
        return status;
    }

    public String getPurpose() {
        return purpose;
    }

    public Instant getConsentedAt() {
        return consentedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }

    public UserAccount getDecidedBy() {
        return decidedBy;
    }

    public String getDecisionReason() {
        return decisionReason;
    }
}
