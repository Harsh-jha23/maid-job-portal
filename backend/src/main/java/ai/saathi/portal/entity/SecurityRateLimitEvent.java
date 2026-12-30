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
        name = "security_rate_limit_events",
        indexes = @Index(
                name = "idx_rate_limit_category_key_time",
                columnList = "category,key_hash,created_at"))
public class SecurityRateLimitEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", columnDefinition = "BINARY(16)", nullable = false, updatable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 24)
    private RateLimitCategory category;

    @Column(name = "key_hash", nullable = false, length = 64)
    private String keyHash;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected SecurityRateLimitEvent() {
    }

    public static SecurityRateLimitEvent create(RateLimitCategory category, String keyHash, Instant now) {
        SecurityRateLimitEvent event = new SecurityRateLimitEvent();
        event.category = category;
        event.keyHash = keyHash;
        event.createdAt = now;
        return event;
    }
}
