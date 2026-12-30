package ai.saathi.portal.dto;

import java.time.Instant;
import java.util.UUID;

public record JobModerationHistoryResponse(
        UUID id,
        String action,
        String reason,
        UUID administratorUserId,
        Instant occurredAt) {
}
