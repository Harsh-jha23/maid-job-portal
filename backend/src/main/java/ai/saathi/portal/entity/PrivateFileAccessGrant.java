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
@Table(
        name = "private_file_access_grants",
        indexes = @Index(name = "idx_private_file_grants_expiry", columnList = "expires_at"))
public class PrivateFileAccessGrant {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", columnDefinition = "BINARY(16)", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "token_hash", nullable = false, length = 64, unique = true)
    private String tokenHash;

    @Column(name = "object_key", nullable = false, length = 200)
    private String objectKey;

    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;

    @Column(name = "download_name", nullable = false, length = 120)
    private String downloadName;

    @Column(name = "inline_allowed", nullable = false)
    private boolean inlineAllowed;

    @Column(name = "access_reason", nullable = false, length = 500)
    private String accessReason;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "created_by_user_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_private_file_grants_user"))
    private UserAccount createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "consumed_at")
    private Instant consumedAt;

    protected PrivateFileAccessGrant() {
    }

    public static PrivateFileAccessGrant create(
            String tokenHash,
            String objectKey,
            String contentType,
            String downloadName,
            boolean inlineAllowed,
            String accessReason,
            UserAccount createdBy,
            Instant createdAt,
            Instant expiresAt) {
        PrivateFileAccessGrant grant = new PrivateFileAccessGrant();
        grant.tokenHash = tokenHash;
        grant.objectKey = objectKey;
        grant.contentType = contentType;
        grant.downloadName = downloadName;
        grant.inlineAllowed = inlineAllowed;
        grant.accessReason = accessReason;
        grant.createdBy = createdBy;
        grant.createdAt = createdAt;
        grant.expiresAt = expiresAt;
        return grant;
    }

    public boolean isUsable(Instant now) {
        return consumedAt == null && expiresAt.isAfter(now);
    }

    public void consume(Instant now) {
        this.consumedAt = now;
    }

    public String getObjectKey() {
        return objectKey;
    }

    public UUID getId() { return id; }
    public UserAccount getCreatedBy() { return createdBy; }
    public String getAccessReason() { return accessReason; }

    public String getContentType() {
        return contentType;
    }

    public String getDownloadName() {
        return downloadName;
    }

    public boolean isInlineAllowed() {
        return inlineAllowed;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }
}
