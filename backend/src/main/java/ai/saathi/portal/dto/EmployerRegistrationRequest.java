package ai.saathi.portal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import ai.saathi.portal.validation.PhoneNumber;

public record EmployerRegistrationRequest(
        @NotBlank @PhoneNumber String phoneNumber,
        @NotBlank @Size(min = 12, max = 72) String password,
        @NotBlank @Size(max = 200) String phoneVerificationGrant,
        @NotBlank @Size(max = 100) String displayName,
        @Size(max = 1000) String description,
        @NotBlank @Size(max = 80) String city,
        @NotBlank @Size(max = 100) String locality) {
}
