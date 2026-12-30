package ai.saathi.portal.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import ai.saathi.portal.dto.AdminHistoryResponse;
import ai.saathi.portal.service.AdminAuditService;

@RestController
@RequestMapping("/api/v1/admin/audit")
@PreAuthorize("hasRole('ADMIN')")
public class AdminAuditController {
    private final AdminAuditService auditService;

    public AdminAuditController(AdminAuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping
    public List<AdminHistoryResponse> history(
            @RequestParam @NotBlank String resourceType,
            @RequestParam UUID resourceId) {
        return auditService.history(resourceType, resourceId);
    }
}
