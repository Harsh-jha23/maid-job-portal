package ai.saathi.portal.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import ai.saathi.portal.entity.AdminAuditEvent;

public interface AdminAuditEventRepository extends JpaRepository<AdminAuditEvent, UUID> {
    List<AdminAuditEvent> findByResourceTypeAndResourceIdOrderByOccurredAtDesc(String resourceType, String resourceId);
}
