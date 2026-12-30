package ai.saathi.portal.controller;

import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ai.saathi.portal.security.PortalPrincipal;

import ai.saathi.portal.dto.EmployerProfileResponse;
import ai.saathi.portal.dto.WorkerProfileResponse;
import ai.saathi.portal.service.EmployerProfileService;
import ai.saathi.portal.service.WorkerProfileService;
import ai.saathi.portal.service.AdminAuditService;

@RestController
@RequestMapping("/api/v1/admin/profiles")
@PreAuthorize("hasRole('ADMIN')")
public class AdminProfileReviewController {
    private final WorkerProfileService workerProfileService;
    private final EmployerProfileService employerProfileService;
    private final AdminAuditService auditService;

    public AdminProfileReviewController(
            WorkerProfileService workerProfileService,
            EmployerProfileService employerProfileService,
            AdminAuditService auditService) {
        this.workerProfileService = workerProfileService;
        this.employerProfileService = employerProfileService;
        this.auditService = auditService;
    }

    @GetMapping("/workers/{userId}")
    public WorkerProfileResponse worker(
            @PathVariable UUID userId,
            @AuthenticationPrincipal PortalPrincipal administrator) {
        auditService.record(
                administrator.getUserId(), "WORKER_PROFILE_VIEWED", "USER", userId,
                "Authorized administrative profile review");
        return workerProfileService.getForAdmin(userId);
    }

    @GetMapping("/employers/{userId}")
    public EmployerProfileResponse employer(
            @PathVariable UUID userId,
            @AuthenticationPrincipal PortalPrincipal administrator) {
        auditService.record(
                administrator.getUserId(), "EMPLOYER_PROFILE_VIEWED", "USER", userId,
                "Authorized administrative profile review");
        return employerProfileService.getForAdmin(userId);
    }
}
