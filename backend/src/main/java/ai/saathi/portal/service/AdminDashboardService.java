package ai.saathi.portal.service;

import java.time.Instant;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ai.saathi.portal.dto.AdminDashboardStatisticsResponse;
import ai.saathi.portal.entity.AccountStatus;
import ai.saathi.portal.entity.JobApplicationStatus;
import ai.saathi.portal.entity.JobStatus;
import ai.saathi.portal.entity.ReportStatus;
import ai.saathi.portal.entity.UserRole;
import ai.saathi.portal.entity.VerificationStatus;
import ai.saathi.portal.repository.IdentityVerificationRequestRepository;
import ai.saathi.portal.repository.JobApplicationRepository;
import ai.saathi.portal.repository.JobPostingRepository;
import ai.saathi.portal.repository.UserAccountRepository;
import ai.saathi.portal.repository.UserReportRepository;

@Service
public class AdminDashboardService {
    private final UserAccountRepository userAccounts;
    private final JobPostingRepository jobs;
    private final JobApplicationRepository applications;
    private final IdentityVerificationRequestRepository verifications;
    private final UserReportRepository reports;

    public AdminDashboardService(
            UserAccountRepository userAccounts,
            JobPostingRepository jobs,
            JobApplicationRepository applications,
            IdentityVerificationRequestRepository verifications,
            UserReportRepository reports) {
        this.userAccounts = userAccounts;
        this.jobs = jobs;
        this.applications = applications;
        this.verifications = verifications;
        this.reports = reports;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public AdminDashboardStatisticsResponse statistics() {
        return new AdminDashboardStatisticsResponse(
                userAccounts.countByRole(UserRole.WORKER),
                userAccounts.countByRole(UserRole.EMPLOYER),
                jobs.count(),
                jobs.countOpenJobs(Instant.now()),
                jobs.countByStatus(JobStatus.FILLED),
                applications.countByStatus(JobApplicationStatus.PENDING),
                verifications.countByStatusAndUserAccount_Role(VerificationStatus.PENDING, UserRole.WORKER),
                verifications.countByStatusAndUserAccount_Role(VerificationStatus.PENDING, UserRole.EMPLOYER),
                userAccounts.countByStatus(AccountStatus.SUSPENDED),
                reports.countDistinctTargetJobs(java.util.List.of(ReportStatus.OPEN, ReportStatus.IN_REVIEW)),
                reports.countDistinctTargetUsers(java.util.List.of(ReportStatus.OPEN, ReportStatus.IN_REVIEW)),
                reports.countByStatusIn(java.util.List.of(ReportStatus.OPEN, ReportStatus.IN_REVIEW)));
    }
}
