package ai.saathi.portal.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record JobApplicationDetailResponse(
        UUID id,
        UUID jobId,
        String title,
        String employer,
        String status,
        Instant appliedAt,
        Instant updatedAt,
        Instant statusChangedAt,
        JobPostingResponse job,
        List<ApplicationStatusHistoryResponse> history) {
}
