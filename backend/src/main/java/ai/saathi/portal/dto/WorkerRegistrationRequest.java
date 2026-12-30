package ai.saathi.portal.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;

import ai.saathi.portal.validation.Adult;
import ai.saathi.portal.validation.PhoneNumber;

public record WorkerRegistrationRequest(
        @NotBlank @PhoneNumber String phoneNumber,
        @NotBlank @Size(min = 12, max = 72) String password,
        @NotBlank @Size(max = 200) String phoneVerificationGrant,
        @NotBlank @Size(max = 100) String fullName,
        @NotNull @Past @Adult LocalDate dateOfBirth,
        @NotBlank @Size(max = 80) String city,
        @NotBlank @Size(max = 100) String locality,
        @DecimalMin("0.00") BigDecimal preferredSalaryMin,
        @DecimalMin("0.00") BigDecimal preferredSalaryMax,
        @Size(max = 1000) String skillsSummary) {
}
