package ai.saathi.portal.dto;

import java.time.Instant;
import java.util.UUID;

import ai.saathi.portal.entity.ProfileVisibility;
import ai.saathi.portal.entity.PropertyType;
import ai.saathi.portal.entity.VerificationStatus;

public record EmployerProfileResponse(
        UUID id,
        UUID userId,
        String displayName,
        String phoneNumber,
        boolean phoneVerified,
        String email,
        String description,
        String residentialAddress,
        String city,
        String locality,
        String state,
        String postalCode,
        PropertyType propertyType,
        ProfileVisibility visibility,
        VerificationStatus verificationStatus,
        int completionPercentage,
        Instant createdAt,
        Instant updatedAt) {
}
