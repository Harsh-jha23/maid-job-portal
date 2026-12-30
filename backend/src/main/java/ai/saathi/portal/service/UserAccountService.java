package ai.saathi.portal.service;

import java.util.UUID;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ai.saathi.portal.dto.UserAccountResponse;
import ai.saathi.portal.dto.AdminHistoryResponse;
import ai.saathi.portal.entity.AccountStatusEvent;
import ai.saathi.portal.entity.AccountStatus;
import ai.saathi.portal.entity.UserRole;
import ai.saathi.portal.exception.ConflictException;
import ai.saathi.portal.exception.ResourceNotFoundException;
import ai.saathi.portal.mapper.UserAccountMapper;
import ai.saathi.portal.repository.AccountStatusEventRepository;
import ai.saathi.portal.repository.UserAccountRepository;
import ai.saathi.portal.repository.WorkerProfileRepository;
import ai.saathi.portal.repository.EmployerProfileRepository;
import ai.saathi.portal.repository.AdminAuditEventRepository;

@Service
public class UserAccountService {
    private final UserAccountRepository userAccountRepository;
    private final UserAccountMapper userAccountMapper;
    private final AccountStatusEventRepository accountStatusEventRepository;
    private final WorkerProfileRepository workerProfiles;
    private final EmployerProfileRepository employerProfiles;
    private final AdminAuditService auditService;
    private final AdminAuditEventRepository auditRepository;

    public UserAccountService(
            UserAccountRepository userAccountRepository,
            UserAccountMapper userAccountMapper,
            AccountStatusEventRepository accountStatusEventRepository,
            WorkerProfileRepository workerProfiles,
            EmployerProfileRepository employerProfiles,
            AdminAuditService auditService,
            AdminAuditEventRepository auditRepository) {
        this.userAccountRepository = userAccountRepository;
        this.userAccountMapper = userAccountMapper;
        this.accountStatusEventRepository = accountStatusEventRepository;
        this.workerProfiles = workerProfiles;
        this.employerProfiles = employerProfiles;
        this.auditService = auditService;
        this.auditRepository = auditRepository;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public UserAccountResponse getRequired(UUID userId) {
        return userAccountRepository.findById(userId)
                .map(this::toAdminResponse)
                .orElseThrow(() -> new ResourceNotFoundException("The account was not found."));
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public Page<UserAccountResponse> search(
            String search,
            UserRole role,
            AccountStatus status,
            Pageable pageable) {
        String normalizedSearch = search == null || search.isBlank()
                ? null
                : search.trim();
        return userAccountRepository.searchDirectory(normalizedSearch, role, status, pageable)
                .map(this::toAdminResponse);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public List<AdminHistoryResponse> history(UUID userId) {
        var account = userAccountRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("The account was not found."));
        java.util.ArrayList<AdminHistoryResponse> history = new java.util.ArrayList<>();
        history.add(new AdminHistoryResponse(
                account.getId(),
                "ACCOUNT_CREATED",
                null,
                "ACTIVE",
                null,
                "Account created",
                account.getCreatedAt()));
        accountStatusEventRepository.findByUserAccount_IdOrderByCreatedAtDesc(userId).forEach(event ->
                history.add(new AdminHistoryResponse(
                        event.getId(),
                        "ACCOUNT_STATUS",
                        event.getPreviousStatus().name(),
                        event.getNewStatus().name(),
                        event.getActor().getId(),
                        event.getReason(),
                        event.getCreatedAt())));
        auditRepository.findByResourceTypeAndResourceIdOrderByOccurredAtDesc("USER", userId.toString())
                .stream()
                .filter(event -> !event.getActionType().startsWith("ACCOUNT_"))
                .forEach(event -> history.add(new AdminHistoryResponse(
                        event.getId(),
                        event.getActionType(),
                        null,
                        null,
                        event.getActor().getId(),
                        event.getReason(),
                        event.getOccurredAt())));
        history.sort(java.util.Comparator.comparing(AdminHistoryResponse::occurredAt).reversed());
        return history;
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public void suspend(UUID userId, UUID actorId, String reason) {
        var target = userAccountRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("The account was not found."));
        var actor = userAccountRepository.findById(actorId)
                .orElseThrow(() -> new ResourceNotFoundException("The administrator account was not found."));
        if (userId.equals(actorId)) {
            throw new ConflictException("Administrators cannot suspend their own account.");
        }
        if (target.getStatus() != AccountStatus.ACTIVE) {
            throw new ConflictException("Only active accounts can be suspended.");
        }
        if (target.getRole() == UserRole.ADMIN
                && userAccountRepository.countByRoleAndStatus(UserRole.ADMIN, AccountStatus.ACTIVE) <= 1) {
            throw new ConflictException("The last active administrator cannot be suspended.");
        }
        AccountStatus previous = target.getStatus();
        target.suspend(reason.trim());
        accountStatusEventRepository.save(AccountStatusEvent.create(
                target, actor, previous, AccountStatus.SUSPENDED, reason.trim()));
        auditService.record(actorId, "ACCOUNT_SUSPENDED", "USER", userId, reason.trim());
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public void reinstate(UUID userId, UUID actorId, String reason) {
        var target = userAccountRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("The account was not found."));
        var actor = userAccountRepository.findById(actorId)
                .orElseThrow(() -> new ResourceNotFoundException("The administrator account was not found."));
        if (target.getStatus() != AccountStatus.SUSPENDED) {
            throw new ConflictException("Only suspended accounts can be reinstated.");
        }
        AccountStatus previous = target.getStatus();
        target.reinstate();
        accountStatusEventRepository.save(AccountStatusEvent.create(
                target, actor, previous, AccountStatus.ACTIVE, reason.trim()));
        auditService.record(actorId, "ACCOUNT_REACTIVATED", "USER", userId, reason.trim());
    }

    private UserAccountResponse toAdminResponse(ai.saathi.portal.entity.UserAccount account) {
        String displayName = switch (account.getRole()) {
            case WORKER -> workerProfiles.findByUserAccount_Id(account.getId())
                    .map(ai.saathi.portal.entity.WorkerProfile::getFullName).orElse(null);
            case EMPLOYER -> employerProfiles.findByUserAccount_Id(account.getId())
                    .map(ai.saathi.portal.entity.EmployerProfile::getDisplayName).orElse(null);
            default -> "Administrator";
        };
        return userAccountMapper.toResponse(account, displayName);
    }
}
