package ai.saathi.portal.dto;

import java.time.Instant;

public record OtpVerificationResponse(String verificationGrant, Instant expiresAt) {
}
