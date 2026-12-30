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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import ai.saathi.portal.dto.JobModerationHistoryResponse;
import ai.saathi.portal.dto.JobModerationRequest;
import ai.saathi.portal.dto.JobModerationResponse;
import ai.saathi.portal.security.PortalPrincipal;
import ai.saathi.portal.service.JobModerationService;

@RestController
@RequestMapping("/api/v1/admin/jobs")
@PreAuthorize("hasRole('ADMIN')")
public class AdminJobModerationController {
    private final JobModerationService moderationService;

    public AdminJobModerationController(JobModerationService moderationService) {
        this.moderationService = moderationService;
    }

    @GetMapping
    public List<JobModerationResponse> list(@RequestParam(defaultValue = "needs-review") String queue) {
        return moderationService.list(queue);
    }

    @PostMapping("/{jobId}/moderation")
    public JobModerationResponse decide(
            @AuthenticationPrincipal PortalPrincipal principal,
            @PathVariable UUID jobId,
            @Valid @RequestBody JobModerationRequest request) {
        return moderationService.decide(principal.getUserId(), jobId, request);
    }

    @GetMapping("/{jobId}/moderation-history")
    public List<JobModerationHistoryResponse> history(@PathVariable UUID jobId) {
        return moderationService.history(jobId);
    }
}
