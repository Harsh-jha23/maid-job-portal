package ai.saathi.portal.controller;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import ai.saathi.portal.dto.IdentityVerificationResponse;
import ai.saathi.portal.dto.IdentityVerificationSubmissionRequest;
import ai.saathi.portal.dto.VerificationEvidenceResponse;
import ai.saathi.portal.security.PortalPrincipal;
import ai.saathi.portal.service.IdentityVerificationService;

@RestController
@RequestMapping("/api/v1/identity-verifications")
@PreAuthorize("hasAnyRole('WORKER','EMPLOYER')")
public class IdentityVerificationController {
    private final IdentityVerificationService identityVerificationService;

    public IdentityVerificationController(IdentityVerificationService identityVerificationService) {
        this.identityVerificationService = identityVerificationService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public IdentityVerificationResponse submit(
            @AuthenticationPrincipal PortalPrincipal principal,
            @Valid @org.springframework.web.bind.annotation.RequestBody
                    IdentityVerificationSubmissionRequest request) {
        return identityVerificationService.submit(principal.getUserId(), request);
    }

    @GetMapping
    public List<IdentityVerificationResponse> listMine(
            @AuthenticationPrincipal PortalPrincipal principal) {
        return identityVerificationService.listMine(principal.getUserId());
    }

    @PostMapping("/{requestId}/evidence")
    @ResponseStatus(HttpStatus.CREATED)
    public VerificationEvidenceResponse upload(
            @AuthenticationPrincipal PortalPrincipal principal,
            @PathVariable UUID requestId,
            @RequestParam("file") MultipartFile file) throws IOException {
        return identityVerificationService.upload(principal.getUserId(), requestId, file);
    }

    @DeleteMapping("/{requestId}/evidence/{evidenceId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @AuthenticationPrincipal PortalPrincipal principal,
            @PathVariable UUID requestId,
            @PathVariable UUID evidenceId) throws IOException {
        identityVerificationService.deleteMine(principal.getUserId(), requestId, evidenceId);
    }
}
