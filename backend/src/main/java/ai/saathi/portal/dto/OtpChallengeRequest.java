package ai.saathi.portal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import ai.saathi.portal.entity.OtpPurpose;
import ai.saathi.portal.validation.PhoneNumber;

public record OtpChallengeRequest(
        @NotBlank @PhoneNumber String phoneNumber,
        @NotNull OtpPurpose purpose) {
}
