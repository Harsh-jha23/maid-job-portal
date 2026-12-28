package ai.saathi.portal.dto;

import java.time.Instant;
import java.util.UUID;

import ai.saathi.portal.entity.VerificationStatus;

public record VerificationHistoryResponse(
        UUID id,
        UUID userId,
        String role,
        VerificationStatus status,
        String purpose,
        Instant createdAt,
        Instant decidedAt,
        UUID reviewerUserId,
        String decisionReason) {
}
