package ai.saathi.portal.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import ai.saathi.portal.entity.ProfileVisibility;
import ai.saathi.portal.entity.PropertyType;

public record EmployerProfileRequest(
        @NotBlank @Size(max = 100) String displayName,
        @Email @Size(max = 254) String email,
        @Size(max = 1000) String description,
        @Size(max = 300) String residentialAddress,
        @NotBlank @Size(max = 80) String city,
        @NotBlank @Size(max = 100) String locality,
        @NotBlank @Size(max = 100) String state,
        @NotBlank @Pattern(regexp = "[0-9]{6}", message = "PIN code must contain six digits") String postalCode,
        PropertyType propertyType,
        ProfileVisibility visibility) {
}
