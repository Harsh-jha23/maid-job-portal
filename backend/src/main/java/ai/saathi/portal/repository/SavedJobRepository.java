package ai.saathi.portal.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import ai.saathi.portal.entity.SavedJob;

public interface SavedJobRepository extends JpaRepository<SavedJob, UUID> {
    boolean existsByWorker_IdAndJob_Id(UUID workerId, UUID jobId);

    Optional<SavedJob> findByWorker_IdAndJob_Id(UUID workerId, UUID jobId);

    @Query("""
            select saved from SavedJob saved
            join fetch saved.job job
            join job.employer employer
            where saved.worker.id = :workerId
              and job.status = ai.saathi.portal.entity.JobStatus.ACTIVE
              and job.expiresAt > :now
              and employer.status = ai.saathi.portal.entity.AccountStatus.ACTIVE
            order by saved.createdAt desc
            """)
    List<SavedJob> findAvailableForWorker(
            @Param("workerId") UUID workerId, @Param("now") Instant now);

    void deleteByWorker_IdAndJob_Id(UUID workerId, UUID jobId);
}
