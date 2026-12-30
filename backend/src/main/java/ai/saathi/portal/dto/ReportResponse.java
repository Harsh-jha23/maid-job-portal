package ai.saathi.portal.dto;

import java.time.Instant;
import java.util.UUID;

import ai.saathi.portal.entity.ReportStatus;

public record ReportResponse(
        UUID id,
        UUID jobId,
        UUID userId,
        String subject,
        String category,
        String description,
        ReportStatus status,
        Instant createdAt,
        Instant resolvedAt,
        String resolutionReason) {
}
