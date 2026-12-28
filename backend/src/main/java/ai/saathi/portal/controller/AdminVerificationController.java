package ai.saathi.portal.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import ai.saathi.portal.dto.IdentityVerificationDecisionRequest;
import ai.saathi.portal.dto.IdentityVerificationResponse;
import ai.saathi.portal.dto.PrivateFileAccessResponse;
import ai.saathi.portal.dto.PrivateFileAccessRequest;
import ai.saathi.portal.dto.VerificationEvidenceResponse;
import ai.saathi.portal.dto.VerificationHistoryResponse;
import ai.saathi.portal.entity.UserRole;
import ai.saathi.portal.security.PortalPrincipal;
import ai.saathi.portal.service.IdentityVerificationService;

@RestController
@RequestMapping("/api/v1/admin/verification-requests")
@PreAuthorize("hasRole('ADMIN')")
@Validated
public class AdminVerificationController {
    private final IdentityVerificationService identityVerificationService;

    public AdminVerificationController(IdentityVerificationService identityVerificationService) {
        this.identityVerificationService = identityVerificationService;
    }

    @GetMapping
    public List<IdentityVerificationResponse> pending(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int size,
            @RequestParam(required = false) UserRole role) {
        return identityVerificationService.listPending(page, size, role);
    }

    @GetMapping("/history/{userId}")
    public List<VerificationHistoryResponse> history(@PathVariable UUID userId) {
        return identityVerificationService.history(userId);
    }

    @GetMapping("/{requestId}/evidence")
    public List<VerificationEvidenceResponse> evidence(
            @AuthenticationPrincipal PortalPrincipal principal,
            @PathVariable UUID requestId) {
        return identityVerificationService.listEvidence(principal.getUserId(), requestId);
    }

    @PostMapping("/{requestId}/decision")
    public IdentityVerificationResponse decide(
            @AuthenticationPrincipal PortalPrincipal principal,
            @PathVariable UUID requestId,
            @Valid @RequestBody IdentityVerificationDecisionRequest request) {
        return identityVerificationService.decide(principal.getUserId(), requestId, request);
    }

    @PostMapping("/evidence/{evidenceId}/access-link")
    @ResponseStatus(HttpStatus.CREATED)
    public PrivateFileAccessResponse accessLink(
            @AuthenticationPrincipal PortalPrincipal principal,
            @PathVariable UUID evidenceId,
            @Valid @RequestBody PrivateFileAccessRequest request) {
        return identityVerificationService.createAccessLink(
                principal.getUserId(),
                evidenceId,
                request.reason());
    }
}
