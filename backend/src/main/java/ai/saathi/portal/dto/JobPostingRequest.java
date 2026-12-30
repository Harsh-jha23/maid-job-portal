package ai.saathi.portal.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import ai.saathi.portal.entity.PaymentFrequency;

public record JobPostingRequest(
        @NotBlank @Size(max = 100) String title,
        @NotBlank @Size(max = 80) String category,
        @NotBlank @Size(min = 40, max = 5000) String description,
        @NotBlank @Size(min = 20, max = 4000) String dailyDuties,
        @NotBlank @Size(max = 80) String city,
        @NotBlank @Size(max = 100) String state,
        @NotBlank @Size(max = 100) String locality,
        @NotBlank @Pattern(regexp = "^[0-9]{6}$") String postalCode,
        @NotNull @DecimalMin("1.00") @Digits(integer = 10, fraction = 2) BigDecimal salaryMin,
        @NotNull @DecimalMin("1.00") @Digits(integer = 10, fraction = 2) BigDecimal salaryMax,
        @NotNull PaymentFrequency paymentFrequency,
        @NotNull LocalTime workStartTime,
        @NotNull LocalTime workEndTime,
        @Min(1) @Max(6) int workingDaysPerWeek,
        @NotBlank @Size(max = 100) String weeklyRestDays,
        boolean foodProvided,
        boolean accommodationProvided,
        @Min(1) @Max(100) int vacancies,
        @NotBlank @Size(max = 1000) String experienceRequirements,
        @NotNull LocalDate preferredJoiningDate) {
}
