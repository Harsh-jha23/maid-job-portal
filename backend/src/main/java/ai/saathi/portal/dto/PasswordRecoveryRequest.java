package ai.saathi.portal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PasswordRecoveryRequest(
        @NotBlank @Size(max = 200) String verificationGrant,
        @NotBlank @Size(min = 12, max = 72) String newPassword) {
}
