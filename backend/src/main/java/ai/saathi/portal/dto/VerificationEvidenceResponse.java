package ai.saathi.portal.dto;

import java.time.Instant;
import java.util.UUID;

public record VerificationEvidenceResponse(
        UUID id,
        String contentType,
        long fileSize,
        Instant uploadedAt) {
}
