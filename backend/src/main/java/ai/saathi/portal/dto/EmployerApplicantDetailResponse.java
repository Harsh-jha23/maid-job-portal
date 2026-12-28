package ai.saathi.portal.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record EmployerApplicantDetailResponse(
        UUID applicationId,
        UUID jobId,
        String jobTitle,
        String status,
        Instant appliedAt,
        Instant statusChangedAt,
        String workerName,
        String city,
        String locality,
        String state,
        BigDecimal experienceYears,
        String experienceSummary,
        String skillsSummary,
        List<String> categories,
        List<String> skills,
        List<String> languages,
        String workingHours,
        String availability,
        String identityVerificationStatus,
        List<ApplicationStatusHistoryResponse> history) {
}
