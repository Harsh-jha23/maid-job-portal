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
        name = "verification_evidence",
        indexes = @Index(name = "idx_verification_evidence_request", columnList = "verification_request_id"))
public class VerificationEvidence {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", columnDefinition = "BINARY(16)", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "verification_request_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_verification_evidence_request"))
    private IdentityVerificationRequest verificationRequest;

    @Column(name = "object_key", nullable = false, length = 200, unique = true)
    private String objectKey;

    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;

    @Column(name = "file_size", nullable = false)
    private long fileSize;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    protected VerificationEvidence() {
    }

    public static VerificationEvidence create(
            IdentityVerificationRequest request,
            String objectKey,
            String contentType,
            long fileSize,
            Instant now) {
        VerificationEvidence evidence = new VerificationEvidence();
        evidence.verificationRequest = request;
        evidence.objectKey = objectKey;
        evidence.contentType = contentType;
        evidence.fileSize = fileSize;
        evidence.createdAt = now;
        return evidence;
    }

    public void markDeleted(Instant now) {
        this.deletedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public IdentityVerificationRequest getVerificationRequest() {
        return verificationRequest;
    }

    public String getObjectKey() {
        return objectKey;
    }

    public String getContentType() {
        return contentType;
    }

    public long getFileSize() {
        return fileSize;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getDeletedAt() {
        return deletedAt;
    }
}
