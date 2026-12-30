package ai.saathi.portal.dto;

import java.time.Instant;

public record ApiHealthResponse(String status, String service, Instant timestamp) {
}
