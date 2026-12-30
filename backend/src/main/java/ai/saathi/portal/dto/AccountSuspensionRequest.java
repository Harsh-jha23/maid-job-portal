package ai.saathi.portal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AccountSuspensionRequest(
        @NotBlank @Size(min = 5, max = 500) String reason) {
}
