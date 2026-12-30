package ai.saathi.portal.service;

import java.io.IOException;
import java.io.InputStream;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import ai.saathi.portal.dto.IdentityVerificationDecisionRequest;
import ai.saathi.portal.dto.IdentityVerificationResponse;
import ai.saathi.portal.dto.IdentityVerificationSubmissionRequest;
import ai.saathi.portal.dto.VerificationHistoryResponse;
import ai.saathi.portal.dto.PrivateFileAccessResponse;
import ai.saathi.portal.dto.VerificationEvidenceResponse;
import ai.saathi.portal.entity.EmployerProfile;
import ai.saathi.portal.entity.IdentityVerificationRequest;
import ai.saathi.portal.entity.PrivateFileAccessGrant;
import ai.saathi.portal.entity.UserAccount;
import ai.saathi.portal.entity.VerificationEvidence;
import ai.saathi.portal.entity.VerificationStatus;
import ai.saathi.portal.entity.WorkerProfile;
import ai.saathi.portal.exception.ConflictException;
import ai.saathi.portal.exception.InvalidRequestException;
import ai.saathi.portal.exception.OtpRejectedException;
import ai.saathi.portal.exception.ResourceNotFoundException;
import ai.saathi.portal.repository.EmployerProfileRepository;
import ai.saathi.portal.repository.IdentityVerificationRequestRepository;
import ai.saathi.portal.repository.PrivateFileAccessGrantRepository;
import ai.saathi.portal.repository.UserAccountRepository;
import ai.saathi.portal.repository.VerificationEvidenceRepository;
import ai.saathi.portal.repository.WorkerProfileRepository;
import ai.saathi.portal.security.SecurityHashService;
import ai.saathi.portal.storage.PrivateEvidenceStorage;

@Service
public class IdentityVerificationService {
    private static final long MAX_EVIDENCE_BYTES = 5 * 1024 * 1024;
    private static final Duration ACCESS_LINK_LIFETIME = Duration.ofMinutes(2);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final IdentityVerificationRequestRepository requestRepository;
    private final VerificationEvidenceRepository evidenceRepository;
    private final PrivateFileAccessGrantRepository accessGrantRepository;
    private final UserAccountRepository userAccountRepository;
    private final WorkerProfileRepository workerProfileRepository;
    private final EmployerProfileRepository employerProfileRepository;
    private final PrivateEvidenceStorage storage;
    private final SecurityHashService hashService;
    private final AdminAuditService auditService;

    public IdentityVerificationService(
            IdentityVerificationRequestRepository requestRepository,
            VerificationEvidenceRepository evidenceRepository,
            PrivateFileAccessGrantRepository accessGrantRepository,
            UserAccountRepository userAccountRepository,
            WorkerProfileRepository workerProfileRepository,
            EmployerProfileRepository employerProfileRepository,
            PrivateEvidenceStorage storage,
            SecurityHashService hashService,
            AdminAuditService auditService) {
        this.requestRepository = requestRepository;
        this.evidenceRepository = evidenceRepository;
        this.accessGrantRepository = accessGrantRepository;
        this.userAccountRepository = userAccountRepository;
        this.workerProfileRepository = workerProfileRepository;
        this.employerProfileRepository = employerProfileRepository;
        this.storage = storage;
        this.hashService = hashService;
        this.auditService = auditService;
    }

    @Transactional
    public IdentityVerificationResponse submit(
            UUID userId,
            IdentityVerificationSubmissionRequest submission) {
        if (!submission.consent()) {
            throw new InvalidRequestException("Consent is required before requesting identity verification.");
        }
        UserAccount account = requireAccount(userId);
        if (requestRepository.existsByUserAccount_IdAndStatus(userId, VerificationStatus.PENDING)) {
            throw new ConflictException("An identity verification request is already pending.");
        }
        IdentityVerificationRequest request = requestRepository.save(
                IdentityVerificationRequest.submit(account, submission.purpose().trim(), Instant.now()));
        setProfileStatus(account, VerificationStatus.PENDING);
        return toResponse(request);
    }

    @Transactional(readOnly = true)
    public List<IdentityVerificationResponse> listMine(UUID userId) {
        return requestRepository.findByUserAccount_IdOrderByCreatedAtDesc(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public VerificationEvidenceResponse upload(
            UUID userId,
            UUID requestId,
            MultipartFile file) throws IOException {
        IdentityVerificationRequest request = requestRepository.findByIdAndUserAccount_Id(requestId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("The verification request was not found."));
        if (request.getStatus() != VerificationStatus.PENDING) {
            throw new InvalidRequestException("Evidence can only be uploaded to a pending request.");
        }
        if (file.isEmpty() || file.getSize() > MAX_EVIDENCE_BYTES) {
            throw new InvalidRequestException("Evidence must be a non-empty file of at most 5 MB.");
        }
        String mediaType = detectEvidenceType(file);
        String objectKey = UUID.randomUUID().toString();
        try (InputStream input = file.getInputStream()) {
            storage.store(input, objectKey);
        }
        VerificationEvidence evidence = evidenceRepository.save(VerificationEvidence.create(
                request,
                objectKey,
                mediaType,
                file.getSize(),
                Instant.now()));
        return toEvidenceResponse(evidence);
    }

    @Transactional(readOnly = true)
    public List<IdentityVerificationResponse> listPending(int page, int size) {
        return requestRepository.findByStatusOrderByCreatedAtAsc(
                        VerificationStatus.PENDING,
                        PageRequest.of(page, size))
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<IdentityVerificationResponse> listPending(
            int page, int size, ai.saathi.portal.entity.UserRole role) {
        var pageable = PageRequest.of(page, size);
        var requests = role == null
                ? requestRepository.findByStatusOrderByCreatedAtAsc(VerificationStatus.PENDING, pageable)
                : requestRepository.findByStatusAndUserAccount_RoleOrderByCreatedAtAsc(
                        VerificationStatus.PENDING, role, pageable);
        return requests.stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public List<VerificationHistoryResponse> history(UUID userId) {
        return requestRepository.findByUserAccount_IdOrderByCreatedAtDesc(userId).stream()
                .map(request -> new VerificationHistoryResponse(
                        request.getId(),
                        request.getUserAccount().getId(),
                        request.getUserAccount().getRole().name(),
                        request.getStatus(),
                        request.getPurpose(),
                        request.getCreatedAt(),
                        request.getDecidedAt(),
                        request.getDecidedBy() == null ? null : request.getDecidedBy().getId(),
                        request.getDecisionReason()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<VerificationEvidenceResponse> listEvidence(UUID adminId, UUID requestId) {
        if (!requestRepository.existsById(requestId)) {
            throw new ResourceNotFoundException("The verification request was not found.");
        }
        auditService.record(
                adminId,
                "VERIFICATION_EVIDENCE_METADATA_VIEWED",
                "VERIFICATION_REQUEST",
                requestId,
                "Authorized verification case review");
        return evidenceRepository.findByVerificationRequest_IdAndDeletedAtIsNull(requestId).stream()
                .map(this::toEvidenceResponse)
                .toList();
    }

    @Transactional
    public IdentityVerificationResponse decide(
            UUID adminId,
            UUID requestId,
            IdentityVerificationDecisionRequest decision) {
        if (decision.status() != VerificationStatus.VERIFIED
                && decision.status() != VerificationStatus.REJECTED) {
            throw new InvalidRequestException("A review decision must be VERIFIED or REJECTED.");
        }
        IdentityVerificationRequest request = requestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("The verification request was not found."));
        if (request.getStatus() != VerificationStatus.PENDING) {
            throw new ConflictException("This verification request has already been reviewed.");
        }
        UserAccount administrator = requireAccount(adminId);
        request.decide(administrator, decision.status(), decision.reason().trim(), Instant.now());
        setProfileStatus(request.getUserAccount(), decision.status());
        auditService.record(
                adminId,
                "VERIFICATION_" + decision.status().name(),
                "VERIFICATION_REQUEST",
                requestId,
                decision.reason().trim());
        return toResponse(request);
    }

    @Transactional
    public PrivateFileAccessResponse createAccessLink(UUID adminId, UUID evidenceId, String reason) {
        VerificationEvidence evidence = evidenceRepository.findByIdAndDeletedAtIsNull(evidenceId)
                .orElseThrow(() -> new ResourceNotFoundException("The verification evidence was not found."));
        UserAccount admin = requireAccount(adminId);
        byte[] raw = new byte[32];
        SECURE_RANDOM.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        Instant now = Instant.now();
        Instant expires = now.plus(ACCESS_LINK_LIFETIME);
        accessGrantRepository.save(PrivateFileAccessGrant.create(
                hashService.hash("private-file-access", token),
                evidence.getObjectKey(),
                evidence.getContentType(),
                "identity-evidence-" + evidence.getId() + extensionFor(evidence.getContentType()),
                false,
                reason.trim(),
                admin,
                now,
                expires));
        auditService.record(
                adminId,
                "VERIFICATION_EVIDENCE_ACCESSED",
                "VERIFICATION_REQUEST",
                evidence.getVerificationRequest().getId(),
                reason.trim());
        return new PrivateFileAccessResponse("/api/v1/private-files/" + token, expires);
    }

    @Transactional
    public PrivateFileContent consumeAccessLink(String token) throws IOException {
        PrivateFileAccessGrant grant = accessGrantRepository
                .findByTokenHashForUpdate(hashService.hash("private-file-access", token))
                .filter(item -> item.isUsable(Instant.now()))
                .orElseThrow(OtpRejectedException::new);
        grant.consume(Instant.now());
        try (InputStream input = storage.open(grant.getObjectKey())) {
            byte[] content = input.readAllBytes();
            VerificationEvidence evidence = evidenceRepository
                    .findByObjectKeyAndDeletedAtIsNull(grant.getObjectKey())
                    .orElseThrow(() -> new ResourceNotFoundException("The verification evidence was not found."));
            auditService.record(
                    grant.getCreatedBy().getId(),
                    "VERIFICATION_EVIDENCE_OPENED",
                    "VERIFICATION_REQUEST",
                    evidence.getVerificationRequest().getId(),
                    grant.getAccessReason());
            return new PrivateFileContent(content, grant.getContentType(), grant.getDownloadName());
        }
    }

    @Transactional
    public void deleteMine(UUID userId, UUID requestId, UUID evidenceId) throws IOException {
        VerificationEvidence evidence = evidenceRepository
                .findByIdAndVerificationRequest_UserAccount_IdAndDeletedAtIsNull(evidenceId, userId)
                .filter(item -> item.getVerificationRequest().getId().equals(requestId))
                .orElseThrow(() -> new ResourceNotFoundException("The verification evidence was not found."));
        accessGrantRepository.deleteByObjectKey(evidence.getObjectKey());
        storage.delete(evidence.getObjectKey());
        evidenceRepository.delete(evidence);
    }

    private String detectEvidenceType(MultipartFile file) throws IOException {
        byte[] header = new byte[8];
        int read;
        try (InputStream stream = file.getInputStream()) {
            read = stream.read(header);
        }
        if (read >= 5
                && header[0] == '%'
                && header[1] == 'P'
                && header[2] == 'D'
                && header[3] == 'F'
                && header[4] == '-') {
            return "application/pdf";
        }
        if (read >= 3
                && (header[0] & 0xff) == 0xff
                && (header[1] & 0xff) == 0xd8
                && (header[2] & 0xff) == 0xff) {
            return "image/jpeg";
        }
        if (read == 8
                && (header[0] & 0xff) == 0x89
                && header[1] == 'P'
                && header[2] == 'N'
                && header[3] == 'G'
                && (header[4] & 0xff) == 0x0d
                && (header[5] & 0xff) == 0x0a
                && (header[6] & 0xff) == 0x1a
                && (header[7] & 0xff) == 0x0a) {
            return "image/png";
        }
        throw new InvalidRequestException("Only PDF, JPEG, or PNG evidence files are accepted.");
    }

    private String extensionFor(String contentType) {
        return switch (contentType) {
            case "application/pdf" -> ".pdf";
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            default -> "";
        };
    }

    private void setProfileStatus(UserAccount account, VerificationStatus status) {
        if (account.getRole() == ai.saathi.portal.entity.UserRole.WORKER) {
            WorkerProfile profile = workerProfileRepository.findByUserAccount_Id(account.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("The worker profile was not found."));
            profile.setVerificationStatus(status);
        } else if (account.getRole() == ai.saathi.portal.entity.UserRole.EMPLOYER) {
            EmployerProfile profile = employerProfileRepository.findByUserAccount_Id(account.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("The employer profile was not found."));
            profile.setVerificationStatus(status);
        } else {
            throw new InvalidRequestException("Administrator accounts do not have identity profiles.");
        }
    }

    private UserAccount requireAccount(UUID userId) {
        return userAccountRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("The account was not found."));
    }

    private IdentityVerificationResponse toResponse(IdentityVerificationRequest request) {
        String displayName = switch (request.getUserAccount().getRole()) {
            case WORKER -> workerProfileRepository.findByUserAccount_Id(request.getUserAccount().getId())
                    .map(WorkerProfile::getFullName).orElse(null);
            case EMPLOYER -> employerProfileRepository.findByUserAccount_Id(request.getUserAccount().getId())
                    .map(EmployerProfile::getDisplayName).orElse(null);
            case ADMIN -> null;
        };
        return new IdentityVerificationResponse(
                request.getId(),
                request.getUserAccount().getId(),
                displayName,
                request.getUserAccount().getRole().name(),
                request.getStatus(),
                request.getPurpose(),
                request.getCreatedAt(),
                request.getDecidedAt(),
                request.getDecisionReason());
    }

    private VerificationEvidenceResponse toEvidenceResponse(VerificationEvidence evidence) {
        return new VerificationEvidenceResponse(
                evidence.getId(),
                evidence.getContentType(),
                evidence.getFileSize(),
                evidence.getCreatedAt());
    }

    public record PrivateFileContent(byte[] bytes, String contentType, String downloadName) {
    }
}
