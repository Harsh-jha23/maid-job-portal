package ai.saathi.portal.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import ai.saathi.portal.dto.ReportDecisionRequest;
import ai.saathi.portal.dto.ReportResponse;
import ai.saathi.portal.security.PortalPrincipal;
import ai.saathi.portal.service.ReportService;

@RestController
@RequestMapping("/api/v1/admin/reports")
@PreAuthorize("hasRole('ADMIN')")
public class AdminReportController {
    private final ReportService reportService;

    public AdminReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping
    public List<ReportResponse> list() {
        return reportService.list();
    }

    @PostMapping("/{reportId}/decision")
    public ReportResponse decide(
            @AuthenticationPrincipal PortalPrincipal principal,
            @PathVariable UUID reportId,
            @Valid @RequestBody ReportDecisionRequest request) {
        return reportService.decide(principal.getUserId(), reportId, request);
    }
}
