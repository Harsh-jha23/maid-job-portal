package ai.saathi.portal.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ai.saathi.portal.dto.ReportDecisionRequest;
import ai.saathi.portal.dto.ReportResponse;
import ai.saathi.portal.dto.ReportSubmissionRequest;
import ai.saathi.portal.entity.JobPosting;
import ai.saathi.portal.entity.ReportStatus;
import ai.saathi.portal.entity.UserAccount;
import ai.saathi.portal.entity.UserReport;
import ai.saathi.portal.entity.UserRole;
import ai.saathi.portal.exception.ConflictException;
import ai.saathi.portal.exception.InvalidRequestException;
import ai.saathi.portal.exception.ResourceNotFoundException;
import ai.saathi.portal.repository.JobPostingRepository;
import ai.saathi.portal.repository.UserAccountRepository;
import ai.saathi.portal.repository.UserReportRepository;

@Service
public class ReportService {
    private final UserReportRepository reports;
    private final UserAccountRepository users;
    private final JobPostingRepository jobs;
    private final AdminAuditService audit;

    public ReportService(
            UserReportRepository reports,
            UserAccountRepository users,
            JobPostingRepository jobs,
            AdminAuditService audit) {
        this.reports = reports;
        this.users = users;
        this.jobs = jobs;
        this.audit = audit;
    }

    @Transactional
    @PreAuthorize("hasAnyRole('WORKER','EMPLOYER')")
    public ReportResponse submit(UUID reporterId, ReportSubmissionRequest request) {
        if (request.jobId() != null && request.userId() != null) {
            throw new InvalidRequestException("A report may identify a job or a user, not both.");
        }
        String category = request.category().trim().toUpperCase(java.util.Locale.ROOT);
        if (request.jobId() == null && request.userId() == null && !category.equals("COMPLAINT")) {
            throw new InvalidRequestException("A report without a job or account target must be a COMPLAINT.");
        }
        UserAccount reporter = requireUser(reporterId);
        JobPosting job = request.jobId() == null ? null : jobs.findById(request.jobId())
                .orElseThrow(() -> new ResourceNotFoundException("The reported job was not found."));
        UserAccount target = request.userId() == null ? null : requireUser(request.userId());
        if (target != null && (target.getId().equals(reporterId) || target.getRole() == UserRole.ADMIN)) {
            throw new InvalidRequestException("You cannot report your own account or an administrator account.");
        }
        UserReport report = reports.save(UserReport.create(
                reporter,
                job,
                target,
                category,
                request.description().trim()));
        return toResponse(report);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('WORKER','EMPLOYER')")
    public List<ReportResponse> mine(UUID reporterId) {
        return reports.findByReporter_IdOrderByCreatedAtDesc(reporterId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public List<ReportResponse> list() {
        return reports.findAllForAdmin().stream().map(this::toResponse).toList();
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public ReportResponse decide(UUID adminId, UUID reportId, ReportDecisionRequest decision) {
        if (decision.status() != ReportStatus.IN_REVIEW
                && decision.status() != ReportStatus.RESOLVED
                && decision.status() != ReportStatus.DISMISSED) {
            throw new InvalidRequestException("A report must be marked IN_REVIEW, RESOLVED, or DISMISSED.");
        }
        UserReport report = reports.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("The report was not found."));
        if (report.getStatus() == ReportStatus.RESOLVED || report.getStatus() == ReportStatus.DISMISSED) {
            throw new ConflictException("This report has already been closed.");
        }
        UserAccount admin = requireUser(adminId);
        String reason = decision.reason().trim();
        if (decision.status() == ReportStatus.IN_REVIEW) {
            report.markInReview(Instant.now());
        } else {
            report.resolve(admin, decision.status(), reason, Instant.now());
        }
        audit.record(adminId, "REPORT_" + decision.status().name(), "REPORT", reportId, reason);
        return toResponse(report);
    }

    private ReportResponse toResponse(UserReport report) {
        String subject = report.getTargetJob() != null
                ? report.getTargetJob().getTitle()
                : report.getTargetUser() != null
                        ? "Reported account " + report.getTargetUser().getId().toString().substring(0, 8)
                        : "Platform complaint";
        return new ReportResponse(
                report.getId(),
                report.getTargetJob() == null ? null : report.getTargetJob().getId(),
                report.getTargetUser() == null ? null : report.getTargetUser().getId(),
                subject,
                report.getCategory(),
                report.getDescription(),
                report.getStatus(),
                report.getCreatedAt(),
                report.getResolvedAt(),
                report.getResolutionReason());
    }

    private UserAccount requireUser(UUID userId) {
        return users.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("The account was not found."));
    }
}
