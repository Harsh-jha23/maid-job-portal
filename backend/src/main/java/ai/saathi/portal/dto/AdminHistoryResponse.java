package ai.saathi.portal.dto;

import java.time.Instant;
import java.util.UUID;

public record AdminHistoryResponse(
        UUID id,
        String eventType,
        String previousValue,
        String newValue,
        UUID actorUserId,
        String reason,
        Instant occurredAt) {
}
