package ai.saathi.portal.entity;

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
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
        name = "user_accounts",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_user_accounts_phone_number",
                columnNames = "phone_number"),
        indexes = @Index(
                name = "idx_user_accounts_role_status",
                columnList = "role,status"))
public class UserAccount extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", columnDefinition = "BINARY(16)", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "phone_number", nullable = false, length = 24)
    private String phoneNumber;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 16)
    private UserRole role;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private AccountStatus status;

    @Column(name = "phone_verified", nullable = false)
    private boolean phoneVerified;

    @Column(name = "credential_version", nullable = false)
    private int credentialVersion;

    @Column(name = "suspended_at")
    private java.time.Instant suspendedAt;

    @Column(name = "suspension_reason", length = 500)
    private String suspensionReason;

    protected UserAccount() {
    }

    public static UserAccount pending(String phoneNumber, String passwordHash, UserRole role) {
        UserAccount account = new UserAccount();
        account.phoneNumber = phoneNumber;
        account.passwordHash = passwordHash;
        account.role = role;
        account.status = AccountStatus.PENDING;
        account.phoneVerified = false;
        return account;
    }

    public static UserAccount registered(String phoneNumber, String passwordHash, UserRole role) {
        UserAccount account = pending(phoneNumber, passwordHash, role);
        account.status = AccountStatus.ACTIVE;
        account.phoneVerified = true;
        return account;
    }

    public static UserAccount administrator(String phoneNumber, String passwordHash) {
        UserAccount account = registered(phoneNumber, passwordHash, UserRole.ADMIN);
        return account;
    }

    public void changePassword(String passwordHash) {
        this.passwordHash = passwordHash;
        this.credentialVersion++;
    }

    public void suspend(String reason) {
        this.status = AccountStatus.SUSPENDED;
        this.suspendedAt = java.time.Instant.now();
        this.suspensionReason = reason;
        this.credentialVersion++;
    }

    public void reinstate() {
        if (this.status == AccountStatus.SUSPENDED) {
            this.status = AccountStatus.ACTIVE;
            this.suspendedAt = null;
            this.suspensionReason = null;
            this.credentialVersion++;
        }
    }

    public UUID getId() {
        return id;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public UserRole getRole() {
        return role;
    }

    public AccountStatus getStatus() {
        return status;
    }

    public boolean isPhoneVerified() {
        return phoneVerified;
    }

    public void markPhoneVerified() {
        this.phoneVerified = true;
    }

    public int getCredentialVersion() {
        return credentialVersion;
    }

    public java.time.Instant getSuspendedAt() {
        return suspendedAt;
    }

    public String getSuspensionReason() {
        return suspensionReason;
    }
}
