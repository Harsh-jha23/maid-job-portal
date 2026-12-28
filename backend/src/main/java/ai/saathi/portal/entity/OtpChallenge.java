package ai.saathi.portal.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

@Entity
@Table(
        name = "otp_challenges",
        indexes = {
                @Index(name = "idx_otp_challenges_phone_purpose_created", columnList = "phone_number,purpose,created_at"),
                @Index(name = "idx_otp_challenges_expiry", columnList = "expires_at")
        })
public class OtpChallenge {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", columnDefinition = "BINARY(16)", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "phone_number", nullable = false, length = 24)
    private String phoneNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "purpose", nullable = false, length = 32)
    private OtpPurpose purpose;

    @Column(name = "otp_hash", nullable = false, length = 64)
    private String otpHash;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "resend_after", nullable = false)
    private Instant resendAfter;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "consumed_at")
    private Instant consumedAt;

    protected OtpChallenge() {
    }

    public static OtpChallenge issue(
            String phoneNumber,
            OtpPurpose purpose,
            String otpHash,
            Instant now,
            Instant expiresAt,
            Instant resendAfter) {
        OtpChallenge challenge = new OtpChallenge();
        challenge.phoneNumber = phoneNumber;
        challenge.purpose = purpose;
        challenge.otpHash = otpHash;
        challenge.createdAt = now;
        challenge.expiresAt = expiresAt;
        challenge.resendAfter = resendAfter;
        challenge.attemptCount = 0;
        return challenge;
    }

    public void recordFailedAttempt() {
        this.attemptCount++;
    }

    public void consume(Instant now) {
        this.consumedAt = now;
    }

    public boolean isExpired(Instant now) {
        return !expiresAt.isAfter(now);
    }

    public boolean isConsumed() {
        return consumedAt != null;
    }

    public UUID getId() {
        return id;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public OtpPurpose getPurpose() {
        return purpose;
    }

    public String getOtpHash() {
        return otpHash;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getResendAfter() {
        return resendAfter;
    }

    public int getAttemptCount() {
        return attemptCount;
    }

    public Instant getConsumedAt() {
        return consumedAt;
    }
}
