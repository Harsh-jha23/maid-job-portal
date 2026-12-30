package ai.saathi.portal.dto;

import java.time.Instant;
import java.util.UUID;

import ai.saathi.portal.entity.VerificationStatus;

public record IdentityVerificationResponse(
        UUID id,
        UUID userId,
        String displayName,
        String role,
        VerificationStatus status,
        String purpose,
        Instant createdAt,
        Instant decidedAt,
        String decisionReason) {
}
