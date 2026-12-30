package ai.saathi.portal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record IdentityVerificationSubmissionRequest(
        @NotBlank @Size(min = 10, max = 500) String purpose,
        boolean consent) {
}
