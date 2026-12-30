package ai.saathi.portal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record JobModerationRequest(
        @NotBlank String action,
        @NotBlank @Size(min = 5, max = 1000) String reason,
        boolean suspendEmployer) {
}
