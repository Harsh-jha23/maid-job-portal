package ai.saathi.portal.service;

import java.util.List;
import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ai.saathi.portal.dto.JobModerationHistoryResponse;
import ai.saathi.portal.dto.JobModerationRequest;
import ai.saathi.portal.dto.JobModerationResponse;
import ai.saathi.portal.entity.JobModerationEvent;
import ai.saathi.portal.entity.JobPosting;
import ai.saathi.portal.entity.JobStatus;
import ai.saathi.portal.entity.ReportStatus;
import ai.saathi.portal.entity.UserAccount;
import ai.saathi.portal.exception.ConflictException;
import ai.saathi.portal.exception.InvalidRequestException;
import ai.saathi.portal.exception.ResourceNotFoundException;
import ai.saathi.portal.repository.EmployerProfileRepository;
import ai.saathi.portal.repository.JobModerationEventRepository;
import ai.saathi.portal.repository.JobPostingRepository;
import ai.saathi.portal.repository.UserAccountRepository;
import ai.saathi.portal.repository.UserReportRepository;

@Service
public class JobModerationService {
    private final JobPostingRepository jobs;
    private final JobModerationEventRepository history;
    private final UserReportRepository reports;
    private final UserAccountRepository users;
    private final EmployerProfileRepository employerProfiles;
    private final UserAccountService accountService;
    private final AdminAuditService audit;

    public JobModerationService(
            JobPostingRepository jobs,
            JobModerationEventRepository history,
            UserReportRepository reports,
            UserAccountRepository users,
            EmployerProfileRepository employerProfiles,
            UserAccountService accountService,
            AdminAuditService audit) {
        this.jobs = jobs;
        this.history = history;
        this.reports = reports;
        this.users = users;
        this.employerProfiles = employerProfiles;
        this.accountService = accountService;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public List<JobModerationResponse> list(String queue) {
        String filter = queue == null || queue.isBlank() ? "needs-review" : queue;
        List<JobPosting> candidates = jobs.findAllForAdmin();
        boolean all = filter.equalsIgnoreCase("all");
        return candidates.stream()
                .filter(job -> all || filter.equalsIgnoreCase("removed") && job.getStatus() == JobStatus.REMOVED
                        || reports.countByTargetJob_IdAndStatusIn(
                        job.getId(), List.of(ReportStatus.OPEN, ReportStatus.IN_REVIEW)) > 0)
                .filter(job -> !filter.equalsIgnoreCase("removed") || job.getStatus() == JobStatus.REMOVED)
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public JobModerationResponse decide(UUID adminId, UUID jobId, JobModerationRequest request) {
        String action = request.action().trim().toUpperCase(java.util.Locale.ROOT);
        if (!action.equals("KEEP") && !action.equals("REMOVE")) {
            throw new InvalidRequestException("Choose KEEP or REMOVE for a moderation decision.");
        }
        JobPosting job = jobs.findByIdForUpdate(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("The job was not found."));
        UserAccount admin = users.findById(adminId)
                .orElseThrow(() -> new ResourceNotFoundException("The administrator account was not found."));
        if (action.equals("REMOVE")) {
            if (job.getStatus() == JobStatus.REMOVED) {
                throw new ConflictException("This job listing has already been removed.");
            }
            job.changeStatus(JobStatus.REMOVED);
        }
        history.save(JobModerationEvent.create(job, admin, action, request.reason().trim()));
        audit.record(adminId, "JOB_" + action, "JOB", jobId, request.reason().trim());
        if (request.suspendEmployer()) {
            accountService.suspend(job.getEmployer().getId(), adminId, request.reason().trim());
        }
        return toResponse(job);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public List<JobModerationHistoryResponse> history(UUID jobId) {
        if (!jobs.existsById(jobId)) {
            throw new ResourceNotFoundException("The job was not found.");
        }
        return history.findByJob_IdOrderByCreatedAtDesc(jobId).stream()
                .map(event -> new JobModerationHistoryResponse(
                        event.getId(),
                        event.getActionType(),
                        event.getReason(),
                        event.getAdministrator().getId(),
                        event.getCreatedAt()))
                .toList();
    }

    private JobModerationResponse toResponse(JobPosting job) {
        String employerName = employerProfiles.findByUserAccount_Id(job.getEmployer().getId())
                .map(ai.saathi.portal.entity.EmployerProfile::getDisplayName)
                .orElse("Employer");
        return new JobModerationResponse(
                job.getId(),
                job.getTitle(),
                job.getCategory(),
                employerName,
                job.getEmployer().getId(),
                job.getCity(),
                job.getLocality(),
                job.getStatus().name(),
                reports.countByTargetJob_IdAndStatusIn(
                        job.getId(), List.of(ReportStatus.OPEN, ReportStatus.IN_REVIEW)),
                job.getCreatedAt());
    }
}
