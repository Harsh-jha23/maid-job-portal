package ai.saathi.portal.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReportSubmissionRequest(
        UUID jobId,
        UUID userId,
        @NotBlank @Size(max = 60) String category,
        @NotBlank @Size(min = 10, max = 2000) String description) {
}
