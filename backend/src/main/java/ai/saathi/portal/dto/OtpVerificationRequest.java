package ai.saathi.portal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record OtpVerificationRequest(
        @NotBlank @Pattern(regexp = "[0-9]{6}") String code) {
}
