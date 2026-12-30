package ai.saathi.portal.dto;

import jakarta.validation.constraints.NotNull;

import ai.saathi.portal.entity.JobStatus;

public record JobStatusRequest(@NotNull JobStatus status) {
}
