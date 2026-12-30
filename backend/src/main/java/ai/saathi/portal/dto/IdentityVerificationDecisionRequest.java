package ai.saathi.portal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import ai.saathi.portal.entity.VerificationStatus;

public record IdentityVerificationDecisionRequest(
        VerificationStatus status,
        @NotBlank @Size(min = 5, max = 1000) String reason) {
}
