package ai.saathi.portal.dto;

import java.time.Instant;
import java.util.UUID;

public record JobModerationResponse(
        UUID id,
        String title,
        String category,
        String employerName,
        UUID employerUserId,
        String city,
        String locality,
        String status,
        long openReports,
        Instant createdAt) {
}
