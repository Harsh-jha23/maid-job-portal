package ai.saathi.portal.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import ai.saathi.portal.entity.PaymentFrequency;

public record JobPostingResponse(
        UUID id,
        UUID employerUserId,
        String title,
        String category,
        String description,
        String dailyDuties,
        List<String> duties,
        String city,
        String state,
        String locality,
        String postalCode,
        BigDecimal salaryMin,
        BigDecimal salaryMax,
        String currency,
        PaymentFrequency paymentFrequency,
        String frequency,
        LocalTime workStartTime,
        LocalTime workEndTime,
        int workingDaysPerWeek,
        String weeklyRestDays,
        boolean foodProvided,
        boolean accommodationProvided,
        int vacancies,
        String experienceRequirements,
        LocalDate preferredJoiningDate,
        String hours,
        String workingDays,
        String schedule,
        String employer,
        String status,
        Long applicantCount,
        Instant createdAt,
        Instant expiresAt) {
}
