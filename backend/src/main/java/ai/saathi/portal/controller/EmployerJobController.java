package ai.saathi.portal.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import ai.saathi.portal.dto.JobApplicationResponse;
import ai.saathi.portal.dto.JobPostingRequest;
import ai.saathi.portal.dto.JobPostingResponse;
import ai.saathi.portal.dto.JobStatusRequest;
import ai.saathi.portal.dto.ApplicationStatusUpdateRequest;
import ai.saathi.portal.dto.EmployerApplicantDetailResponse;
import ai.saathi.portal.security.PortalPrincipal;
import ai.saathi.portal.service.JobPostingService;
import ai.saathi.portal.service.JobApplicationService;

@RestController
@RequestMapping("/api/v1/employer/jobs")
@PreAuthorize("hasRole('EMPLOYER')")
public class EmployerJobController {
    private final JobPostingService jobPostingService;
    private final JobApplicationService jobApplicationService;

    public EmployerJobController(
            JobPostingService jobPostingService, JobApplicationService jobApplicationService) {
        this.jobPostingService = jobPostingService;
        this.jobApplicationService = jobApplicationService;
    }

    @GetMapping
    public List<JobPostingResponse> listJobs(
            @AuthenticationPrincipal PortalPrincipal principal,
            @RequestParam(required = false) String status) {
        return jobPostingService.listEmployerJobs(principal.getUserId(), status);
    }

    @GetMapping("/{jobId}")
    public JobPostingResponse getJob(
            @AuthenticationPrincipal PortalPrincipal principal,
            @PathVariable UUID jobId) {
        return jobPostingService.getEmployerJob(principal.getUserId(), jobId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public JobPostingResponse createJob(
            @AuthenticationPrincipal PortalPrincipal principal,
            @Valid @RequestBody JobPostingRequest request) {
        return jobPostingService.createJob(principal.getUserId(), request);
    }

    @PutMapping("/{jobId}")
    public JobPostingResponse updateJob(
            @AuthenticationPrincipal PortalPrincipal principal,
            @PathVariable UUID jobId,
            @Valid @RequestBody JobPostingRequest request) {
        return jobPostingService.updateJob(principal.getUserId(), jobId, request);
    }

    @PostMapping("/{jobId}/status")
    public JobPostingResponse updateStatus(
            @AuthenticationPrincipal PortalPrincipal principal,
            @PathVariable UUID jobId,
            @Valid @RequestBody JobStatusRequest request) {
        return jobPostingService.changeStatus(principal.getUserId(), jobId, request.status());
    }

    @PostMapping("/{jobId}/publication")
    public JobPostingResponse publish(
            @AuthenticationPrincipal PortalPrincipal principal,
            @PathVariable UUID jobId) {
        return jobPostingService.changeStatus(
                principal.getUserId(), jobId, ai.saathi.portal.entity.JobStatus.ACTIVE);
    }

    @DeleteMapping("/{jobId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archive(
            @AuthenticationPrincipal PortalPrincipal principal,
            @PathVariable UUID jobId) {
        jobPostingService.archiveJob(principal.getUserId(), jobId);
    }

    @GetMapping("/{jobId}/applications")
    public List<JobApplicationResponse> listApplicants(
            @AuthenticationPrincipal PortalPrincipal principal,
            @PathVariable UUID jobId) {
        return jobApplicationService.listForEmployer(principal.getUserId(), jobId);
    }

    @GetMapping("/{jobId}/applications/{applicationId}")
    public EmployerApplicantDetailResponse getApplicant(
            @AuthenticationPrincipal PortalPrincipal principal,
            @PathVariable UUID jobId,
            @PathVariable UUID applicationId) {
        return jobApplicationService.getApplicant(principal.getUserId(), jobId, applicationId);
    }

    @PatchMapping("/{jobId}/applications/{applicationId}")
    public JobApplicationResponse updateApplicationStatus(
            @AuthenticationPrincipal PortalPrincipal principal,
            @PathVariable UUID jobId,
            @PathVariable UUID applicationId,
            @Valid @RequestBody ApplicationStatusUpdateRequest request) {
        return jobApplicationService.updateStatus(principal.getUserId(), jobId, applicationId, request);
    }
}
