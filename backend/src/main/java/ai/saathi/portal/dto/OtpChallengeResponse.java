package ai.saathi.portal.dto;

import java.time.Instant;
import java.util.UUID;

public record OtpChallengeResponse(
        UUID challengeId,
        Instant expiresAt,
        Instant resendAfter,
        String message,
        String developmentCode) {
}
