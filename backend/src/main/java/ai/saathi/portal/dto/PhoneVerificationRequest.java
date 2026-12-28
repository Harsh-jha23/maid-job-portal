package ai.saathi.portal.dto;

import jakarta.validation.constraints.NotBlank;

import ai.saathi.portal.validation.PhoneNumber;

public record PhoneVerificationRequest(@NotBlank @PhoneNumber String phoneNumber) {
}
