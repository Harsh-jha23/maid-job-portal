package ai.saathi.portal.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

public record JobData(
        String title,
        String category,
        String description,
        String dailyDuties,
        String city,
        String state,
        String locality,
        String postalCode,
        BigDecimal salaryMin,
        BigDecimal salaryMax,
        PaymentFrequency paymentFrequency,
        LocalTime workStartTime,
        LocalTime workEndTime,
        int workingDaysPerWeek,
        String weeklyRestDays,
        boolean foodProvided,
        boolean accommodationProvided,
        int vacancies,
        String experienceRequirements,
        LocalDate preferredJoiningDate) {
}
