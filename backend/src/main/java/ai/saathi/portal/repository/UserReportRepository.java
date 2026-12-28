package ai.saathi.portal.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import ai.saathi.portal.entity.ReportStatus;
import ai.saathi.portal.entity.UserReport;

public interface UserReportRepository extends JpaRepository<UserReport, UUID> {
    @Query("""
            select report from UserReport report
            left join fetch report.targetJob job
            left join fetch job.employer
            left join fetch report.targetUser
            order by report.createdAt desc
            """)
    List<UserReport> findAllForAdmin();

    List<UserReport> findByReporter_IdOrderByCreatedAtDesc(UUID reporterId);

    long countByStatusIn(List<ReportStatus> statuses);

    long countByTargetJob_IdAndStatusIn(UUID jobId, List<ReportStatus> statuses);

    @Query("select count(distinct report.targetJob.id) from UserReport report where report.status in :statuses and report.targetJob is not null")
    long countDistinctTargetJobs(@Param("statuses") List<ReportStatus> statuses);

    @Query("select count(distinct report.targetUser.id) from UserReport report where report.status in :statuses and report.targetUser is not null")
    long countDistinctTargetUsers(@Param("statuses") List<ReportStatus> statuses);

    @Query("""
            select distinct report.targetJob.id from UserReport report
            where report.status in :statuses and report.targetJob is not null
            """)
    List<UUID> findReportedJobIds(@Param("statuses") List<ReportStatus> statuses);
}
