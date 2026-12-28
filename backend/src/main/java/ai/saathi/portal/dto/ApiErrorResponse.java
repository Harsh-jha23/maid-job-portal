package ai.saathi.portal.dto;

import java.time.Instant;
import java.util.List;

public record ApiErrorResponse(
        Instant timestamp,
        int status,
        String code,
        String message,
        List<ApiFieldError> fieldErrors,
        String path,
        String requestId) {
}
