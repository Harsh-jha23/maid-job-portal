package ai.saathi.portal.dto;

import java.time.Instant;
import java.util.UUID;

public record JobApplicationResponse(
        UUID id,
        UUID jobId,
        String title,
        String employer,
        String workerName,
        String city,
        String locality,
        String status,
        Instant appliedAt,
        Instant statusChangedAt,
        Instant updatedAt) {
}
