package ai.saathi.portal.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;

import ai.saathi.portal.entity.JobApplicationStatus;

public record ApplicationStatusUpdateRequest(
        @NotNull
        JobApplicationStatus status,
        @Size(max = 500) String note) {
}
