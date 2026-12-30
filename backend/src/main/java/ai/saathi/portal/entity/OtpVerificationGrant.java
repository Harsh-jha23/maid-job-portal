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
        name = "otp_verification_grants",
        indexes = {
                @Index(name = "uk_otp_grants_hash", columnList = "grant_hash", unique = true),
                @Index(name = "idx_otp_grants_expiry", columnList = "expires_at")
        })
public class OtpVerificationGrant {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", columnDefinition = "BINARY(16)", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "grant_hash", nullable = false, length = 64)
    private String grantHash;

    @Column(name = "phone_number", nullable = false, length = 24)
    private String phoneNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "purpose", nullable = false, length = 32)
    private OtpPurpose purpose;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "consumed_at")
    private Instant consumedAt;

    protected OtpVerificationGrant() {
    }

    public static OtpVerificationGrant issue(
            String grantHash,
            String phoneNumber,
            OtpPurpose purpose,
            Instant now,
            Instant expiresAt) {
        OtpVerificationGrant grant = new OtpVerificationGrant();
        grant.grantHash = grantHash;
        grant.phoneNumber = phoneNumber;
        grant.purpose = purpose;
        grant.createdAt = now;
        grant.expiresAt = expiresAt;
        return grant;
    }

    public void consume(Instant now) {
        this.consumedAt = now;
    }

    public boolean isUsable(Instant now, String phone, OtpPurpose expectedPurpose) {
        return consumedAt == null
                && expiresAt.isAfter(now)
                && phoneNumber.equals(phone)
                && purpose == expectedPurpose;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public OtpPurpose getPurpose() {
        return purpose;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getConsumedAt() {
        return consumedAt;
    }
}
