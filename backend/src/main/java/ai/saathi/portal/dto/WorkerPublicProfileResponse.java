package ai.saathi.portal.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import ai.saathi.portal.entity.Availability;
import ai.saathi.portal.entity.PaymentFrequency;
import ai.saathi.portal.entity.VerificationStatus;

public record WorkerPublicProfileResponse(
        UUID id,
        String fullName,
        String city,
        String locality,
        BigDecimal experienceYears,
        String experienceSummary,
        List<String> workCategories,
        List<String> skills,
        List<String> languages,
        List<WorkerProfileResponse.PreferredLocation> preferredLocations,
        BigDecimal expectedSalary,
        PaymentFrequency paymentFrequency,
        Availability availability,
        VerificationStatus identityVerificationStatus,
        String photoUrl) {
}
