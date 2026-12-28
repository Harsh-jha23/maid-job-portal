package ai.saathi.portal.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import ai.saathi.portal.entity.JobApplicationStatusHistory;

public interface JobApplicationStatusHistoryRepository
        extends JpaRepository<JobApplicationStatusHistory, UUID> {
    List<JobApplicationStatusHistory> findByApplication_IdOrderByChangedAtAscIdAsc(UUID applicationId);
}
