package ai.saathi.portal.dto;

import java.time.Instant;

public record ApplicationStatusHistoryResponse(
        String previousStatus,
        String status,
        String actorRole,
        Instant changedAt,
        String note) {
}
