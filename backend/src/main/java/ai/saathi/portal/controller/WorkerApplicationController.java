package ai.saathi.portal.controller;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import ai.saathi.portal.dto.JobApplicationResponse;
import ai.saathi.portal.dto.JobApplicationDetailResponse;
import ai.saathi.portal.security.PortalPrincipal;
import ai.saathi.portal.service.JobApplicationService;

@RestController
@RequestMapping("/api/v1/worker/applications")
@PreAuthorize("hasRole('WORKER')")
public class WorkerApplicationController {
    private final JobApplicationService jobApplicationService;

    public WorkerApplicationController(JobApplicationService jobApplicationService) {
        this.jobApplicationService = jobApplicationService;
    }

    @GetMapping
    public List<JobApplicationResponse> listApplications(@AuthenticationPrincipal PortalPrincipal principal) {
        return jobApplicationService.listForWorker(principal.getUserId());
    }

    @GetMapping("/{applicationId}")
    public JobApplicationDetailResponse getApplication(
            @AuthenticationPrincipal PortalPrincipal principal,
            @PathVariable java.util.UUID applicationId) {
        return jobApplicationService.getWorkerApplication(principal.getUserId(), applicationId);
    }

    @PostMapping("/{applicationId}/withdraw")
    public JobApplicationResponse withdraw(
            @AuthenticationPrincipal PortalPrincipal principal,
            @PathVariable java.util.UUID applicationId) {
        return jobApplicationService.withdraw(principal.getUserId(), applicationId);
    }
}
