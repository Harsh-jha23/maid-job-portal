package ai.saathi.portal.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import ai.saathi.portal.dto.JobPostingResponse;
import ai.saathi.portal.security.PortalPrincipal;
import ai.saathi.portal.service.JobApplicationService;

@RestController
@RequestMapping("/api/v1/worker/saved-jobs")
@PreAuthorize("hasRole('WORKER')")
public class WorkerSavedJobController {
    private final JobApplicationService jobApplicationService;

    public WorkerSavedJobController(JobApplicationService jobApplicationService) {
        this.jobApplicationService = jobApplicationService;
    }

    @GetMapping
    public List<JobPostingResponse> listSavedJobs(@AuthenticationPrincipal PortalPrincipal principal) {
        return jobApplicationService.listSavedJobs(principal.getUserId());
    }

    @PutMapping("/{jobId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void saveJob(
            @AuthenticationPrincipal PortalPrincipal principal,
            @PathVariable UUID jobId) {
        jobApplicationService.saveJob(principal.getUserId(), jobId);
    }

    @DeleteMapping("/{jobId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeSavedJob(
            @AuthenticationPrincipal PortalPrincipal principal,
            @PathVariable UUID jobId) {
        jobApplicationService.removeSavedJob(principal.getUserId(), jobId);
    }
}
