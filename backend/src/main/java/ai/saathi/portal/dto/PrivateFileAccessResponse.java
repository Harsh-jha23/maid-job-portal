package ai.saathi.portal.dto;

import java.time.Instant;

public record PrivateFileAccessResponse(String accessPath, Instant expiresAt) {
}
