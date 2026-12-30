package ai.saathi.portal.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import ai.saathi.portal.dto.ApplicationStatusHistoryResponse;
import ai.saathi.portal.dto.ApplicationStatusUpdateRequest;
import ai.saathi.portal.dto.EmployerApplicantDetailResponse;
import ai.saathi.portal.dto.JobApplicationDetailResponse;
import ai.saathi.portal.dto.JobApplicationResponse;
import ai.saathi.portal.dto.JobPostingResponse;
import ai.saathi.portal.entity.AccountStatus;
import ai.saathi.portal.entity.JobApplication;
import ai.saathi.portal.entity.JobApplicationStatus;
import ai.saathi.portal.entity.JobApplicationStatusHistory;
import ai.saathi.portal.entity.JobPosting;
import ai.saathi.portal.entity.JobStatus;
import ai.saathi.portal.entity.SavedJob;
import ai.saathi.portal.entity.UserAccount;
import ai.saathi.portal.entity.UserRole;
import ai.saathi.portal.entity.WorkerProfile;
import ai.saathi.portal.entity.WorkerProfileAttributeType;
import ai.saathi.portal.exception.ConflictException;
import ai.saathi.portal.exception.InvalidRequestException;
import ai.saathi.portal.exception.ResourceNotFoundException;
import ai.saathi.portal.repository.EmployerProfileRepository;
import ai.saathi.portal.repository.JobApplicationRepository;
import ai.saathi.portal.repository.JobApplicationStatusHistoryRepository;
import ai.saathi.portal.repository.JobPostingRepository;
import ai.saathi.portal.repository.SavedJobRepository;
import ai.saathi.portal.repository.UserAccountRepository;
import ai.saathi.portal.repository.WorkerProfileRepository;

@Service
@Validated
public class JobApplicationService {
    private final JobApplicationRepository applicationRepository;
    private final JobApplicationStatusHistoryRepository historyRepository;
    private final JobPostingRepository jobRepository;
    private final SavedJobRepository savedJobRepository;
    private final UserAccountRepository userAccountRepository;
    private final WorkerProfileRepository workerProfileRepository;
    private final EmployerProfileRepository employerProfileRepository;
    private final JobPostingService jobPostingService;

    public JobApplicationService(
            JobApplicationRepository applicationRepository,
            JobApplicationStatusHistoryRepository historyRepository,
            JobPostingRepository jobRepository,
            SavedJobRepository savedJobRepository,
            UserAccountRepository userAccountRepository,
            WorkerProfileRepository workerProfileRepository,
            EmployerProfileRepository employerProfileRepository,
            JobPostingService jobPostingService) {
        this.applicationRepository = applicationRepository;
        this.historyRepository = historyRepository;
        this.jobRepository = jobRepository;
        this.savedJobRepository = savedJobRepository;
        this.userAccountRepository = userAccountRepository;
        this.workerProfileRepository = workerProfileRepository;
        this.employerProfileRepository = employerProfileRepository;
        this.jobPostingService = jobPostingService;
    }

    @Transactional
    @PreAuthorize("hasRole('WORKER') and principal.userId == #workerId")
    public JobApplicationResponse apply(UUID workerId, UUID jobId) {
        WorkerProfile profile = workerProfileRepository.findByUserAccount_Id(workerId)
                .orElseThrow(() -> new ConflictException("Complete your worker profile before applying."));
        JobPosting job = jobRepository.findByIdForUpdate(jobId)
                .filter(candidate -> candidate.getStatus() == JobStatus.ACTIVE)
                .filter(candidate -> !candidate.isExpired(Instant.now()))
                .filter(candidate -> candidate.getEmployer().getStatus() == AccountStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("The job was not found or is no longer open."));
        if (job.getEmployer().getId().equals(workerId)) {
            throw new InvalidRequestException("You cannot apply to your own job.");
        }
        if (applicationRepository.existsByJob_IdAndWorker_Id(jobId, workerId)) {
            throw new ConflictException("You have already applied to this job.");
        }

        UserAccount worker = userAccountRepository.findById(workerId)
                .orElseThrow(() -> new ResourceNotFoundException("The worker account was not found."));
        JobApplication application = applicationRepository.saveAndFlush(JobApplication.create(job, worker));
        historyRepository.save(JobApplicationStatusHistory.create(
                application, null, JobApplicationStatus.PENDING, worker, UserRole.WORKER.name(),
                application.getStatusChangedAt(), "Application submitted"));
        return toResponse(application, profile.getFullName(), employerName(job));
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('WORKER') and principal.userId == #workerId")
    public List<JobApplicationResponse> listForWorker(UUID workerId) {
        String workerName = workerProfileRepository.findByUserAccount_Id(workerId)
                .map(WorkerProfile::getFullName).orElse("Worker");
        return applicationRepository.findWorkerApplications(workerId).stream()
                .map(application -> toResponse(
                        application,
                        workerName,
                        employerName(application.getJob())))
                .toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('WORKER') and principal.userId == #workerId")
    public JobApplicationDetailResponse getWorkerApplication(UUID workerId, UUID applicationId) {
        JobApplication application = applicationRepository.findWorkerApplication(applicationId, workerId)
                .orElseThrow(() -> new ResourceNotFoundException("The application was not found."));
        JobPostingResponse job = jobPostingService.getApplicationJob(application.getJob().getId());
        return new JobApplicationDetailResponse(
                application.getId(),
                application.getJob().getId(),
                application.getJob().getTitle(),
                employerName(application.getJob()),
                application.getStatus().name(),
                application.getCreatedAt(),
                application.getUpdatedAt(),
                application.getStatusChangedAt(),
                job,
                historyFor(application.getId()));
    }

    @Transactional
    @PreAuthorize("hasRole('WORKER') and principal.userId == #workerId")
    public JobApplicationResponse withdraw(UUID workerId, UUID applicationId) {
        JobApplication application = applicationRepository.findWorkerApplicationForUpdate(applicationId, workerId)
                .orElseThrow(() -> new ResourceNotFoundException("The application was not found."));
        if (application.getStatus() != JobApplicationStatus.PENDING
                && application.getStatus() != JobApplicationStatus.SHORTLISTED) {
            throw new ConflictException("Only pending or shortlisted applications can be withdrawn.");
        }
        UserAccount worker = userAccountRepository.findById(workerId)
                .orElseThrow(() -> new ResourceNotFoundException("The worker account was not found."));
        updateApplicationStatus(
                application, JobApplicationStatus.WITHDRAWN, worker, UserRole.WORKER.name(), "Withdrawn by worker");
        WorkerProfile profile = workerProfileRepository.findByUserAccount_Id(workerId)
                .orElseThrow(() -> new ResourceNotFoundException("The worker profile was not found."));
        return toResponse(application, profile.getFullName(), employerName(application.getJob()));
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('EMPLOYER') and principal.userId == #employerId")
    public List<JobApplicationResponse> listForEmployer(UUID employerId, UUID jobId) {
        requireOwnedJob(employerId, jobId);
        return applicationRepository.findApplicantsForEmployer(jobId, employerId).stream()
                .map(application -> {
                    WorkerProfile profile = workerProfileRepository
                            .findByUserAccount_Id(application.getWorker().getId()).orElse(null);
                    return toResponse(
                            application,
                            profile == null ? "Worker" : profile.getFullName(),
                            employerName(application.getJob()));
                })
                .toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('EMPLOYER') and principal.userId == #employerId")
    public EmployerApplicantDetailResponse getApplicant(
            UUID employerId, UUID jobId, UUID applicationId) {
        requireOwnedJob(employerId, jobId);
        JobApplication application = applicationRepository
                .findEmployerApplication(applicationId, jobId, employerId)
                .orElseThrow(() -> new ResourceNotFoundException("The applicant was not found."));
        WorkerProfile profile = workerProfileRepository
                .findByUserAccount_Id(application.getWorker().getId())
                .orElseThrow(() -> new ResourceNotFoundException("The worker profile is unavailable."));
        return new EmployerApplicantDetailResponse(
                application.getId(),
                jobId,
                application.getJob().getTitle(),
                application.getStatus().name(),
                application.getCreatedAt(),
                application.getStatusChangedAt(),
                profile.getFullName(),
                profile.getCity(),
                profile.getLocality(),
                profile.getState(),
                profile.getExperienceYears(),
                profile.getExperienceSummary(),
                profile.getSkillsSummary(),
                profile.getAttributes().stream()
                        .filter(attribute -> attribute.getType() == WorkerProfileAttributeType.WORK_CATEGORY)
                        .map(attribute -> attribute.getValue()).toList(),
                profile.getAttributes().stream()
                        .filter(attribute -> attribute.getType() == WorkerProfileAttributeType.SKILL)
                        .map(attribute -> attribute.getValue()).toList(),
                profile.getAttributes().stream()
                        .filter(attribute -> attribute.getType() == WorkerProfileAttributeType.LANGUAGE)
                        .map(attribute -> attribute.getValue()).toList(),
                profile.getWorkingHours(),
                profile.getAvailability() == null ? null : profile.getAvailability().name(),
                profile.getVerificationStatus().name(),
                historyFor(application.getId()));
    }

    @Transactional
    @PreAuthorize("hasRole('EMPLOYER') and principal.userId == #employerId")
    public JobApplicationResponse updateStatus(
            UUID employerId,
            UUID jobId,
            UUID applicationId,
            @Valid ApplicationStatusUpdateRequest request) {
        if (request.status() == null) {
            throw new InvalidRequestException("Choose a valid application status.");
        }
        if (request.status() != JobApplicationStatus.SHORTLISTED
                && request.status() != JobApplicationStatus.ACCEPTED
                && request.status() != JobApplicationStatus.REJECTED) {
            throw new InvalidRequestException("Employers may shortlist, accept, or reject applications.");
        }
        JobPosting job = jobRepository.findByIdAndEmployer_IdForUpdate(jobId, employerId)
                .orElseThrow(() -> new ResourceNotFoundException("The job was not found."));
        JobApplication application = applicationRepository
                .findEmployerApplicationForUpdate(applicationId, jobId, employerId)
                .orElseThrow(() -> new ResourceNotFoundException("The applicant was not found."));

        JobApplicationStatus oldStatus = application.getStatus();
        boolean validTransition = oldStatus == JobApplicationStatus.PENDING
                && (request.status() == JobApplicationStatus.SHORTLISTED
                    || request.status() == JobApplicationStatus.ACCEPTED
                    || request.status() == JobApplicationStatus.REJECTED)
                || oldStatus == JobApplicationStatus.SHORTLISTED
                    && (request.status() == JobApplicationStatus.ACCEPTED
                        || request.status() == JobApplicationStatus.REJECTED);
        if (!validTransition) {
            throw new ConflictException("This application cannot transition from "
                    + oldStatus + " to " + request.status() + ".");
        }
        if (request.status() == JobApplicationStatus.ACCEPTED) {
            if (job.getStatus() == JobStatus.FILLED || job.getStatus() == JobStatus.ARCHIVED) {
                throw new ConflictException("This job is no longer accepting hiring decisions.");
            }
            long accepted = applicationRepository.countByJob_IdAndStatus(jobId, JobApplicationStatus.ACCEPTED);
            if (accepted >= job.getVacancies()) {
                throw new ConflictException("All vacancies for this job have already been filled.");
            }
        }

        UserAccount employer = userAccountRepository.findById(employerId)
                .orElseThrow(() -> new ResourceNotFoundException("The employer account was not found."));
        String note = request.note() == null || request.note().isBlank() ? null : request.note().trim();
        updateApplicationStatus(application, request.status(), employer, UserRole.EMPLOYER.name(), note);
        if (request.status() == JobApplicationStatus.ACCEPTED) {
            long acceptedAfter = applicationRepository.countByJob_IdAndStatus(jobId, JobApplicationStatus.ACCEPTED);
            if (acceptedAfter >= job.getVacancies()) {
                job.changeStatus(JobStatus.FILLED);
            }
        }
        return toResponse(application, null, employerName(job));
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('WORKER') and principal.userId == #workerId")
    public List<JobPostingResponse> listSavedJobs(UUID workerId) {
        return savedJobRepository.findAvailableForWorker(workerId, Instant.now()).stream()
                .map(saved -> jobPostingService.getApplicationJob(saved.getJob().getId()))
                .toList();
    }

    @Transactional
    @PreAuthorize("hasRole('WORKER') and principal.userId == #workerId")
    public void saveJob(UUID workerId, UUID jobId) {
        if (!workerProfileRepository.existsByUserAccount_Id(workerId)) {
            throw new ConflictException("Complete your worker profile before saving jobs.");
        }
        if (savedJobRepository.existsByWorker_IdAndJob_Id(workerId, jobId)) {
            return;
        }
        JobPosting job = jobRepository.findByIdForUpdate(jobId)
                .filter(candidate -> candidate.getStatus() == JobStatus.ACTIVE)
                .filter(candidate -> !candidate.isExpired(Instant.now()))
                .filter(candidate -> candidate.getEmployer().getStatus() == AccountStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("The job was not found or is no longer open."));
        UserAccount worker = userAccountRepository.findById(workerId)
                .orElseThrow(() -> new ResourceNotFoundException("The worker account was not found."));
        savedJobRepository.save(SavedJob.create(worker, job));
    }

    @Transactional
    @PreAuthorize("hasRole('WORKER') and principal.userId == #workerId")
    public void removeSavedJob(UUID workerId, UUID jobId) {
        savedJobRepository.deleteByWorker_IdAndJob_Id(workerId, jobId);
    }

    private JobPosting requireOwnedJob(UUID employerId, UUID jobId) {
        return jobRepository.findByIdAndEmployer_Id(jobId, employerId)
                .orElseThrow(() -> new ResourceNotFoundException("The job was not found."));
    }

    private void updateApplicationStatus(
            JobApplication application,
            JobApplicationStatus nextStatus,
            UserAccount actor,
            String actorRole,
            String note) {
        JobApplicationStatus previousStatus = application.getStatus();
        Instant changedAt = Instant.now();
        application.changeStatus(nextStatus, changedAt);
        historyRepository.save(JobApplicationStatusHistory.create(
                application, previousStatus, nextStatus, actor, actorRole, changedAt, note));
    }

    private List<ApplicationStatusHistoryResponse> historyFor(UUID applicationId) {
        return historyRepository.findByApplication_IdOrderByChangedAtAscIdAsc(applicationId).stream()
                .map(event -> new ApplicationStatusHistoryResponse(
                        event.getPreviousStatus() == null ? null : event.getPreviousStatus().name(),
                        event.getNewStatus().name(),
                        event.getActorRole(),
                        event.getChangedAt(),
                        event.getNote()))
                .toList();
    }

    private JobApplicationResponse toResponse(
            JobApplication application, String workerName, String employerName) {
        WorkerProfile profile = workerProfileRepository
                .findByUserAccount_Id(application.getWorker().getId()).orElse(null);
        return new JobApplicationResponse(
                application.getId(),
                application.getJob().getId(),
                application.getJob().getTitle(),
                employerName,
                workerName == null ? profile == null ? "Worker" : profile.getFullName() : workerName,
                profile == null ? null : profile.getCity(),
                profile == null ? null : profile.getLocality(),
                application.getStatus().name(),
                application.getCreatedAt(),
                application.getStatusChangedAt(),
                application.getUpdatedAt());
    }

    private String employerName(JobPosting job) {
        return employerProfileRepository.findByUserAccount_Id(job.getEmployer().getId())
                .map(profile -> profile.getDisplayName())
                .orElse("Employer");
    }
}
