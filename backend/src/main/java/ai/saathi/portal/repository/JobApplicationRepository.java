package ai.saathi.portal.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import ai.saathi.portal.entity.JobApplication;
import ai.saathi.portal.entity.JobApplicationStatus;

public interface JobApplicationRepository extends JpaRepository<JobApplication, UUID> {
    long countByStatus(JobApplicationStatus status);
    boolean existsByJob_IdAndWorker_Id(UUID jobId, UUID workerId);

    long countByJob_Id(UUID jobId);

    long countByJob_IdAndStatus(UUID jobId, JobApplicationStatus status);

    @Query("""
            select application from JobApplication application
            join fetch application.job job
            join fetch job.employer
            where application.id = :applicationId and application.worker.id = :workerId
            """)
    Optional<JobApplication> findWorkerApplication(
            @Param("applicationId") UUID applicationId, @Param("workerId") UUID workerId);

    @Query("""
            select application from JobApplication application
            join fetch application.worker worker
            join fetch application.job job
            where application.id = :applicationId
              and application.job.id = :jobId
              and application.job.employer.id = :employerId
            """)
    Optional<JobApplication> findEmployerApplication(
            @Param("applicationId") UUID applicationId,
            @Param("jobId") UUID jobId,
            @Param("employerId") UUID employerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select application from JobApplication application
            join fetch application.job job
            where application.id = :applicationId
              and application.job.id = :jobId
              and application.job.employer.id = :employerId
            """)
    Optional<JobApplication> findEmployerApplicationForUpdate(
            @Param("applicationId") UUID applicationId,
            @Param("jobId") UUID jobId,
            @Param("employerId") UUID employerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select application from JobApplication application
            join fetch application.job job
            where application.id = :applicationId and application.worker.id = :workerId
            """)
    Optional<JobApplication> findWorkerApplicationForUpdate(
            @Param("applicationId") UUID applicationId, @Param("workerId") UUID workerId);

    @Query("""
            select application from JobApplication application
            join fetch application.worker worker
            where application.job.id = :jobId and application.job.employer.id = :employerId
            order by application.createdAt desc
            """)
    List<JobApplication> findApplicantsForEmployer(
            @Param("jobId") UUID jobId, @Param("employerId") UUID employerId);

    @Query("""
            select application from JobApplication application
            join fetch application.job job
            where application.worker.id = :workerId
            order by application.createdAt desc
            """)
    List<JobApplication> findWorkerApplications(@Param("workerId") UUID workerId);
}
