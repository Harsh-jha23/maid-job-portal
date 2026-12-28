package ai.saathi.portal.dto;

import java.util.List;

public record JobSearchResponse(
        List<JobPostingResponse> content,
        long totalElements,
        int totalPages,
        int number,
        int size,
        boolean hasNext) {
}
