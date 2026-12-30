package ai.saathi.portal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import ai.saathi.portal.entity.UserRole;
import ai.saathi.portal.validation.PhoneNumber;

public record CreateUserAccountRequest(
        @NotBlank @PhoneNumber String phoneNumber,
        @NotBlank @Size(min = 12, max = 72) String password,
        @NotNull UserRole role) {
}
