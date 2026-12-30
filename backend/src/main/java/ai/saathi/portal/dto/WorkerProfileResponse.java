package ai.saathi.portal.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import ai.saathi.portal.entity.Availability;
import ai.saathi.portal.entity.Gender;
import ai.saathi.portal.entity.PaymentFrequency;
import ai.saathi.portal.entity.ProfileVisibility;
import ai.saathi.portal.entity.VerificationStatus;

public record WorkerProfileResponse(
        UUID id,
        UUID userId,
        String fullName,
        String phoneNumber,
        boolean phoneVerified,
        LocalDate dateOfBirth,
        Gender gender,
        String city,
        String locality,
        String state,
        String postalCode,
        BigDecimal preferredSalaryMin,
        BigDecimal preferredSalaryMax,
        BigDecimal expectedSalary,
        PaymentFrequency paymentFrequency,
        BigDecimal experienceYears,
        String experienceSummary,
        String skillsSummary,
        String workingHours,
        Availability availability,
        ProfileVisibility visibility,
        VerificationStatus identityVerificationStatus,
        String photoUrl,
        List<String> workCategories,
        List<String> skills,
        List<String> languages,
        List<PreferredLocation> preferredLocations,
        int completionPercentage,
        Instant createdAt,
        Instant updatedAt) {

    public record PreferredLocation(String city, String locality, String state, String postalCode) {
    }
}
