package ai.saathi.portal.dto;

import java.util.UUID;

import ai.saathi.portal.entity.PropertyType;
import ai.saathi.portal.entity.VerificationStatus;

public record EmployerPublicProfileResponse(
        UUID id,
        String displayName,
        String description,
        String city,
        String locality,
        PropertyType propertyType,
        VerificationStatus verificationStatus) {
}
