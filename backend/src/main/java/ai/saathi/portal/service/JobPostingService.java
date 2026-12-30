package ai.saathi.portal.service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import ai.saathi.portal.dto.JobPostingRequest;
import ai.saathi.portal.dto.JobPostingResponse;
import ai.saathi.portal.dto.JobSearchResponse;
import ai.saathi.portal.entity.AccountStatus;
import ai.saathi.portal.entity.EmployerProfile;
import ai.saathi.portal.entity.JobData;
import ai.saathi.portal.entity.JobPosting;
import ai.saathi.portal.entity.JobStatus;
import ai.saathi.portal.entity.PaymentFrequency;
import ai.saathi.portal.entity.UserAccount;
import ai.saathi.portal.entity.UserRole;
import ai.saathi.portal.exception.ConflictException;
import ai.saathi.portal.exception.InvalidRequestException;
import ai.saathi.portal.exception.ResourceNotFoundException;
import ai.saathi.portal.repository.EmployerProfileRepository;
import ai.saathi.portal.repository.JobApplicationRepository;
import ai.saathi.portal.repository.JobPostingRepository;
import ai.saathi.portal.repository.UserAccountRepository;
import ai.saathi.portal.repository.WorkerProfileRepository;

@Service
@Validated
public class JobPostingService {
    private static final int MAX_PAGE_SIZE = 50;
    private static final int POSTING_LIFETIME_DAYS = 30;
    private static final Set<String> ALLOWED_CATEGORIES =
            Set.of("cleaning", "cooking", "childcare", "elderly care", "other");

    private final JobPostingRepository jobRepository;
    private final JobApplicationRepository applicationRepository;
    private final UserAccountRepository userAccountRepository;
    private final EmployerProfileRepository employerProfileRepository;
    private final WorkerProfileRepository workerProfileRepository;

    public JobPostingService(
            JobPostingRepository jobRepository,
            JobApplicationRepository applicationRepository,
            UserAccountRepository userAccountRepository,
            EmployerProfileRepository employerProfileRepository,
            WorkerProfileRepository workerProfileRepository) {
        this.jobRepository = jobRepository;
        this.applicationRepository = applicationRepository;
        this.userAccountRepository = userAccountRepository;
        this.employerProfileRepository = employerProfileRepository;
        this.workerProfileRepository = workerProfileRepository;
    }

    @Transactional(readOnly = true)
    public JobSearchResponse searchOpenJobs(
            String search, String city, String locality, String postalCode, List<String> categories,
            BigDecimal salaryMin, BigDecimal salaryMax, PaymentFrequency paymentFrequency,
            BigDecimal minDailyHours, BigDecimal maxDailyHours, Boolean accommodation, Boolean food,
            String sort, int page, int size) {
        validateSearch(
                search, city, locality, postalCode, categories, salaryMin, salaryMax,
                paymentFrequency, minDailyHours, maxDailyHours, page, size);
        if (!"NEWEST".equalsIgnoreCase(sort) && !"RELEVANCE".equalsIgnoreCase(sort)) {
            throw new InvalidRequestException("Sort must be NEWEST or RELEVANCE.");
        }
        List<String> normalizedCategories = categories == null || categories.isEmpty()
                ? List.of()
                : categories.stream()
                .filter(value -> value != null && !value.isBlank())
                .map(value -> value.trim().toLowerCase(Locale.ROOT))
                .distinct()
                .toList();
        if (normalizedCategories.isEmpty()) {
            normalizedCategories = ALLOWED_CATEGORIES.stream().toList();
        }
        Pageable pageable = PageRequest.of(page, size);
        boolean relevance = "RELEVANCE".equalsIgnoreCase(sort);
        Page<JobPosting> results = jobRepository.searchOpenJobs(
                Instant.now(),
                normalize(city),
                normalize(locality),
                normalize(postalCode),
                normalizedCategories,
                salaryMin,
                salaryMax,
                paymentFrequency,
                minDailyHours == null ? null : minDailyHours.multiply(BigDecimal.valueOf(60)).intValue(),
                maxDailyHours == null ? null : maxDailyHours.multiply(BigDecimal.valueOf(60)).intValue(),
                accommodation,
                food,
                normalize(search),
                relevance,
                pageable);
        List<JobPostingResponse> content = results.getContent().stream()
                .map(job -> toResponse(job, null))
                .toList();
        return new JobSearchResponse(
                content, results.getTotalElements(), results.getTotalPages(),
                results.getNumber(), results.getSize(), results.hasNext());
    }

    @Transactional(readOnly = true)
    public JobPostingResponse getPublicJob(UUID jobId) {
        JobPosting job = jobRepository.findById(jobId)
                .filter(candidate -> candidate.getStatus() == JobStatus.ACTIVE)
                .filter(candidate -> !candidate.isExpired(Instant.now()))
                .filter(candidate -> candidate.getEmployer().getStatus() == AccountStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("The job was not found or is no longer open."));
        return toResponse(job, null);
    }

    @Transactional(readOnly = true)
    public JobPostingResponse getApplicationJob(UUID jobId) {
        JobPosting job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("The job was not found."));
        return toResponse(job, null);
    }

    @Transactional
    @PreAuthorize("hasRole('EMPLOYER') and principal.userId == #employerId")
    public JobPostingResponse createJob(UUID employerId, @Valid JobPostingRequest request) {
        UserAccount employer = requireActiveEmployer(employerId);
        validatePosting(request);
        requireEmployerProfile(employerId);
        rejectDuplicatePosting(employerId, request, null);
        JobPosting job = JobPosting.create(employer, toData(request), JobStatus.DRAFT,
                Instant.now().plus(Duration.ofDays(POSTING_LIFETIME_DAYS)));
        return toResponse(jobRepository.save(job), 0L);
    }

    @Transactional
    @PreAuthorize("hasRole('EMPLOYER') and principal.userId == #employerId")
    public JobPostingResponse updateJob(UUID employerId, UUID jobId, @Valid JobPostingRequest request) {
        JobPosting job = jobRepository.findByIdAndEmployer_IdForUpdate(jobId, employerId)
                .orElseThrow(() -> new ResourceNotFoundException("The job was not found."));
        if (job.getStatus() == JobStatus.ARCHIVED
                || job.getStatus() == JobStatus.FILLED
                || job.getStatus() == JobStatus.REMOVED) {
            throw new ConflictException("Archived or filled jobs cannot be edited.");
        }
        validatePosting(request);
        rejectDuplicatePosting(employerId, request, jobId);
        job.update(toData(request));
        return toResponse(job, applicationRepository.countByJob_Id(jobId));
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('EMPLOYER') and principal.userId == #employerId")
    public List<JobPostingResponse> listEmployerJobs(UUID employerId, String requestedStatus) {
        String filter = normalize(requestedStatus);
        return jobRepository.findEmployerJobs(employerId, null).stream()
                .filter(job -> filter == null || filter.equalsIgnoreCase(effectiveStatus(job)))
                .map(job -> toResponse(job, applicationRepository.countByJob_Id(job.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('EMPLOYER') and principal.userId == #employerId")
    public JobPostingResponse getEmployerJob(UUID employerId, UUID jobId) {
        JobPosting job = findOwnedJob(employerId, jobId);
        return toResponse(job, applicationRepository.countByJob_Id(jobId));
    }

    @Transactional
    @PreAuthorize("hasRole('EMPLOYER') and principal.userId == #employerId")
    public JobPostingResponse changeStatus(UUID employerId, UUID jobId, JobStatus requestedStatus) {
        JobPosting job = jobRepository.findByIdAndEmployer_IdForUpdate(jobId, employerId)
                .orElseThrow(() -> new ResourceNotFoundException("The job was not found."));
        if (requestedStatus == JobStatus.REMOVED || requestedStatus == JobStatus.ARCHIVED) {
            throw new ConflictException("This job status can only be changed through the appropriate moderation or archive action.");
        }
        if (requestedStatus == JobStatus.ACTIVE) {
            requireActiveEmployer(employerId);
            if (job.getStatus() == JobStatus.ARCHIVED
                    || job.getStatus() == JobStatus.FILLED
                    || job.getStatus() == JobStatus.REMOVED) {
                throw new ConflictException("Archived or filled jobs cannot be reopened.");
            }
            Instant now = Instant.now();
            if (job.getStatus() != JobStatus.ACTIVE || job.isExpired(now)) {
                job.setExpiresAt(now.plus(Duration.ofDays(POSTING_LIFETIME_DAYS)));
            }
        } else if (requestedStatus == JobStatus.PAUSED
                && job.getStatus() != JobStatus.ACTIVE) {
            throw new ConflictException("Only an active job can be paused.");
        } else if (requestedStatus == JobStatus.PAUSED && job.isExpired(Instant.now())) {
            throw new ConflictException("Expired jobs must be reopened before they can be paused.");
        } else if (requestedStatus == JobStatus.FILLED
                && job.getStatus() != JobStatus.ACTIVE
                && job.getStatus() != JobStatus.PAUSED) {
            throw new ConflictException("Only an active or paused job can be marked filled.");
        } else if (requestedStatus == JobStatus.DRAFT
                && job.getStatus() != JobStatus.DRAFT) {
            throw new ConflictException("Only a draft can remain in draft status.");
        }
        job.changeStatus(requestedStatus);
        return toResponse(job, applicationRepository.countByJob_Id(jobId));
    }

    @Transactional
    @PreAuthorize("hasRole('EMPLOYER') and principal.userId == #employerId")
    public void archiveJob(UUID employerId, UUID jobId) {
        JobPosting job = jobRepository.findByIdAndEmployer_IdForUpdate(jobId, employerId)
                .orElseThrow(() -> new ResourceNotFoundException("The job was not found."));
        if (job.getStatus() == JobStatus.REMOVED) {
            throw new ConflictException("A moderated listing cannot be changed by its employer.");
        }
        if (job.getStatus() == JobStatus.ARCHIVED) return;
        job.changeStatus(JobStatus.ARCHIVED);
    }

    private UserAccount requireActiveEmployer(UUID employerId) {
        UserAccount employer = userAccountRepository.findById(employerId)
                .orElseThrow(() -> new ResourceNotFoundException("The employer account was not found."));
        if (employer.getRole() != UserRole.EMPLOYER || employer.getStatus() != AccountStatus.ACTIVE) {
            throw new InvalidRequestException("Only active employer accounts may publish jobs.");
        }
        return employer;
    }

    private EmployerProfile requireEmployerProfile(UUID employerId) {
        return employerProfileRepository.findByUserAccount_Id(employerId)
                .orElseThrow(() -> new ConflictException("Complete your employer profile before posting a job."));
    }

    private JobPosting findOwnedJob(UUID employerId, UUID jobId) {
        return jobRepository.findByIdAndEmployer_Id(jobId, employerId)
                .orElseThrow(() -> new ResourceNotFoundException("The job was not found."));
    }

    private void validatePosting(JobPostingRequest request) {
        if (!ALLOWED_CATEGORIES.contains(request.category().trim().toLowerCase(Locale.ROOT))) {
            throw new InvalidRequestException("Choose a supported work category.");
        }
        if (request.salaryMax().compareTo(request.salaryMin()) < 0) {
            throw new InvalidRequestException("Maximum salary must be greater than or equal to minimum salary.");
        }
        if (request.paymentFrequency() == PaymentFrequency.HOURLY) {
            throw new InvalidRequestException("Job payment frequency must be daily, weekly, or monthly.");
        }
        if (!request.workEndTime().isAfter(request.workStartTime())) {
            throw new InvalidRequestException("Work end time must be later than work start time on the same day.");
        }
        if (request.preferredJoiningDate().isBefore(LocalDate.now())) {
            throw new InvalidRequestException("Preferred joining date cannot be in the past.");
        }
        if (request.weeklyRestDays().isBlank()) {
            throw new InvalidRequestException("Specify the weekly rest day or days.");
        }
        Set<String> validDays = Set.of("monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday");
        List<String> restDays = Arrays.stream(request.weeklyRestDays().split(","))
                .map(String::trim)
                .map(value -> value.toLowerCase(Locale.ROOT))
                .toList();
        if (restDays.stream().anyMatch(day -> !validDays.contains(day))
                || new HashSet<>(restDays).size() != restDays.size()
                || restDays.size() != 7 - request.workingDaysPerWeek()) {
            throw new InvalidRequestException(
                    "List distinct weekday names for weekly rest days; their count must match the weekly schedule.");
        }
    }

    private void rejectDuplicatePosting(UUID employerId, JobPostingRequest request, UUID currentJobId) {
        List<JobStatus> activeStatuses = List.of(JobStatus.DRAFT, JobStatus.ACTIVE, JobStatus.PAUSED);
        boolean duplicate = currentJobId == null
                ? jobRepository.existsByEmployer_IdAndTitleIgnoreCaseAndCityIgnoreCaseAndLocalityIgnoreCaseAndStatusIn(
                        employerId, request.title().trim(), request.city().trim(), request.locality().trim(), activeStatuses)
                : jobRepository.existsByEmployer_IdAndTitleIgnoreCaseAndCityIgnoreCaseAndLocalityIgnoreCaseAndStatusInAndIdNot(
                        employerId, request.title().trim(), request.city().trim(), request.locality().trim(),
                        activeStatuses, currentJobId);
        if (duplicate) {
            throw new ConflictException("An open or draft job with this title and location already exists.");
        }
    }

    private void validateSearch(
            String search, String city, String locality, String postalCode, List<String> categories,
            BigDecimal salaryMin, BigDecimal salaryMax, PaymentFrequency paymentFrequency,
            BigDecimal minHours, BigDecimal maxHours, int page, int size) {
        if (search != null && search.length() > 100
                || city != null && city.length() > 80
                || locality != null && locality.length() > 100
                || postalCode != null && !postalCode.matches("^[0-9]{6}$")
                || categories != null && categories.size() > 10) {
            throw new InvalidRequestException("One or more search filters are invalid or too long.");
        }
        if (categories != null && categories.stream()
                .filter(value -> value != null && !value.isBlank())
                .map(value -> value.trim().toLowerCase(Locale.ROOT))
                .anyMatch(value -> !ALLOWED_CATEGORIES.contains(value))) {
            throw new InvalidRequestException("Choose a supported work category.");
        }
        if (paymentFrequency == PaymentFrequency.HOURLY) {
            throw new InvalidRequestException("Job search supports daily, weekly, or monthly pay.");
        }
        if (salaryMin != null && salaryMin.signum() < 0
                || salaryMax != null && salaryMax.signum() < 0
                || salaryMin != null && salaryMax != null && salaryMax.compareTo(salaryMin) < 0) {
            throw new InvalidRequestException("Salary filter range is invalid.");
        }
        if (minHours != null && minHours.signum() < 0
                || maxHours != null && maxHours.signum() < 0
                || minHours != null && maxHours != null && maxHours.compareTo(minHours) < 0) {
            throw new InvalidRequestException("Working-hours filter range is invalid.");
        }
        if (minHours != null && minHours.compareTo(BigDecimal.valueOf(24)) > 0
                || maxHours != null && maxHours.compareTo(BigDecimal.valueOf(24)) > 0) {
            throw new InvalidRequestException("Daily working hours cannot exceed 24.");
        }
        if (page < 0 || page > 10_000 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidRequestException("Page must be between 0 and 10000 and size between 1 and 50.");
        }
    }

    private JobData toData(JobPostingRequest request) {
        return new JobData(
                request.title().trim(), request.category().trim(), request.description().trim(),
                request.dailyDuties().trim(), request.city().trim(), request.state().trim(),
                request.locality().trim(), request.postalCode().trim(), request.salaryMin(),
                request.salaryMax(), request.paymentFrequency(), request.workStartTime(),
                request.workEndTime(), request.workingDaysPerWeek(), request.weeklyRestDays().trim(),
                request.foodProvided(), request.accommodationProvided(), request.vacancies(),
                request.experienceRequirements().trim(), request.preferredJoiningDate());
    }

    private JobPostingResponse toResponse(JobPosting job, Long applicantCount) {
        EmployerProfile profile = employerProfileRepository.findByUserAccount_Id(job.getEmployer().getId())
                .orElse(null);
        String duties = job.getDailyDuties();
        List<String> dutyList = Arrays.stream(duties.split("\\R"))
                .map(String::trim).filter(value -> !value.isBlank()).toList();
        long hours = job.getWorkingHoursMinutes() / 60;
        long minutes = job.getWorkingHoursMinutes() % 60;
        String hoursLabel = minutes == 0 ? hours + " hours/day"
                : hours + " hours " + minutes + " minutes/day";
        String schedule = job.getWorkStartTime() + "–" + job.getWorkEndTime();
        String status = effectiveStatus(job);
        return new JobPostingResponse(
                job.getId(), job.getEmployer().getId(), job.getTitle(), job.getCategory(),
                job.getDescription(), duties, dutyList, job.getCity(), job.getState(), job.getLocality(),
                job.getPostalCode(), job.getSalaryMin(), job.getSalaryMax(), "INR",
                job.getPaymentFrequency(), job.getPaymentFrequency().name(), job.getWorkStartTime(),
                job.getWorkEndTime(), job.getWorkingDaysPerWeek(), job.getWeeklyRestDays(),
                job.isFoodProvided(), job.isAccommodationProvided(), job.getVacancies(),
                job.getExperienceRequirements(), job.getPreferredJoiningDate(), hoursLabel,
                job.getWorkingDaysPerWeek() + " days/week", schedule,
                profile == null ? "Employer" : profile.getDisplayName(), status, applicantCount,
                job.getCreatedAt(), job.getExpiresAt());
    }

    private String effectiveStatus(JobPosting job) {
        return job.getStatus() == JobStatus.ACTIVE && job.isExpired(Instant.now())
                ? "EXPIRED" : job.getStatus().name();
    }

    private String normalize(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
    }
}
