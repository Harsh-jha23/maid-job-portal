package ai.saathi.portal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import ai.saathi.portal.entity.UserRole;

public record DemoAccountRequest(
        @NotNull UserRole role,
        @NotBlank @Size(min = 12, max = 72) String password) {
}
