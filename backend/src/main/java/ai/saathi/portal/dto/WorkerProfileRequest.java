package ai.saathi.portal.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import ai.saathi.portal.entity.Availability;
import ai.saathi.portal.entity.Gender;
import ai.saathi.portal.entity.PaymentFrequency;
import ai.saathi.portal.entity.ProfileVisibility;
import ai.saathi.portal.validation.Adult;

public record WorkerProfileRequest(
        @NotBlank @Size(max = 100) String fullName,
        @NotNull @Past @Adult LocalDate dateOfBirth,
        Gender gender,
        @NotBlank @Size(max = 80) String city,
        @NotBlank @Size(max = 100) String locality,
        @NotBlank @Size(max = 100) String state,
        @NotBlank @Pattern(regexp = "[0-9]{6}", message = "PIN code must contain six digits") String postalCode,
        @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal preferredSalaryMin,
        @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal preferredSalaryMax,
        @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal expectedSalary,
        PaymentFrequency paymentFrequency,
        @PositiveOrZero @Digits(integer = 2, fraction = 1) BigDecimal experienceYears,
        @Size(max = 2000) String experienceSummary,
        @Size(max = 1000) String skillsSummary,
        @Size(max = 100) String workingHours,
        Availability availability,
        ProfileVisibility visibility,
        @Size(max = 20) List<@NotBlank @Size(max = 80) String> workCategories,
        @Size(max = 30) List<@NotBlank @Size(max = 80) String> skills,
        @Size(max = 20) List<@NotBlank @Size(max = 50) String> languages,
        @Size(max = 20) List<@Valid PreferredLocationRequest> preferredLocations) {

    public record PreferredLocationRequest(
            @NotBlank @Size(max = 80) String city,
            @Size(max = 100) String locality,
            @Size(max = 100) String state,
            @Pattern(regexp = "|[0-9]{6}", message = "PIN code must contain six digits") String postalCode) {
    }
}
