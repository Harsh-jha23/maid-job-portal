package ai.saathi.portal.service;

import java.util.UUID;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ai.saathi.portal.dto.AdminHistoryResponse;
import ai.saathi.portal.entity.AdminAuditEvent;
import ai.saathi.portal.entity.UserAccount;
import ai.saathi.portal.entity.UserRole;
import ai.saathi.portal.exception.ResourceNotFoundException;
import ai.saathi.portal.repository.AdminAuditEventRepository;
import ai.saathi.portal.repository.UserAccountRepository;

@Service
public class AdminAuditService {
    private final AdminAuditEventRepository auditRepository;
    private final UserAccountRepository userAccountRepository;

    public AdminAuditService(
            AdminAuditEventRepository auditRepository,
            UserAccountRepository userAccountRepository) {
        this.auditRepository = auditRepository;
        this.userAccountRepository = userAccountRepository;
    }

    @Transactional
    public void record(UUID actorId, String action, String resourceType, UUID resourceId, String reason) {
        UserAccount actor = userAccountRepository.findById(actorId)
                .orElseThrow(() -> new ResourceNotFoundException("The administrator account was not found."));
        if (actor.getRole() != UserRole.ADMIN) {
            throw new AccessDeniedException("Only administrators may create administrative audit events.");
        }
        auditRepository.save(AdminAuditEvent.create(
                actor, action, resourceType, resourceId == null ? null : resourceId.toString(), reason));
    }

    @Transactional(readOnly = true)
    public java.util.List<AdminHistoryResponse> history(String resourceType, UUID resourceId) {
        return auditRepository.findByResourceTypeAndResourceIdOrderByOccurredAtDesc(
                        resourceType, resourceId.toString())
                .stream()
                .map(event -> new AdminHistoryResponse(
                        event.getId(),
                        event.getActionType(),
                        null,
                        null,
                        event.getActor().getId(),
                        event.getReason(),
                        event.getOccurredAt()))
                .toList();
    }
}
