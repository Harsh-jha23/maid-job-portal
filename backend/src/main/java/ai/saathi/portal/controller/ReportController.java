package ai.saathi.portal.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import ai.saathi.portal.dto.ReportResponse;
import ai.saathi.portal.dto.ReportSubmissionRequest;
import ai.saathi.portal.security.PortalPrincipal;
import ai.saathi.portal.service.ReportService;

@RestController
@RequestMapping("/api/v1/reports")
@PreAuthorize("hasAnyRole('WORKER','EMPLOYER')")
public class ReportController {
    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReportResponse submit(
            @AuthenticationPrincipal PortalPrincipal principal,
            @Valid @RequestBody ReportSubmissionRequest request) {
        return reportService.submit(principal.getUserId(), request);
    }

    @GetMapping("/mine")
    public List<ReportResponse> mine(@AuthenticationPrincipal PortalPrincipal principal) {
        return reportService.mine(principal.getUserId());
    }
}
