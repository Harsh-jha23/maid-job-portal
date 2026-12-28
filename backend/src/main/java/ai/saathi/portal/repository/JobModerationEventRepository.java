package ai.saathi.portal.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import ai.saathi.portal.entity.JobModerationEvent;

public interface JobModerationEventRepository extends JpaRepository<JobModerationEvent, UUID> {
    List<JobModerationEvent> findByJob_IdOrderByCreatedAtDesc(UUID jobId);
}
