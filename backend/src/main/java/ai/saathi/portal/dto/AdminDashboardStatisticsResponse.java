package ai.saathi.portal.dto;

public record AdminDashboardStatisticsResponse(
        long totalWorkers,
        long totalEmployers,
        long totalJobs,
        long openJobs,
        long filledJobs,
        long pendingApplications,
        long pendingWorkerVerifications,
        long pendingEmployerVerifications,
        long suspendedAccounts,
        long reportedJobs,
        long reportedUsers,
        long openReports) {
}
