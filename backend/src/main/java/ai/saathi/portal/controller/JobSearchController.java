package ai.saathi.portal.controller;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import ai.saathi.portal.dto.JobApplicationResponse;
import ai.saathi.portal.dto.JobPostingResponse;
import ai.saathi.portal.dto.JobSearchResponse;
import ai.saathi.portal.entity.PaymentFrequency;
import ai.saathi.portal.security.PortalPrincipal;
import ai.saathi.portal.service.JobPostingService;
import ai.saathi.portal.service.JobApplicationService;

@RestController
@RequestMapping("/api/v1/jobs")
public class JobSearchController {
    private final JobPostingService jobPostingService;
    private final JobApplicationService jobApplicationService;

    public JobSearchController(
            JobPostingService jobPostingService, JobApplicationService jobApplicationService) {
        this.jobPostingService = jobPostingService;
        this.jobApplicationService = jobApplicationService;
    }

    @GetMapping
    public JobSearchResponse searchJobs(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String locality,
            @RequestParam(required = false) String postalCode,
            @RequestParam(required = false) List<String> category,
            @RequestParam(required = false) BigDecimal salaryMin,
            @RequestParam(required = false) BigDecimal salaryMax,
            @RequestParam(required = false) PaymentFrequency paymentFrequency,
            @RequestParam(required = false) BigDecimal minDailyHours,
            @RequestParam(required = false) BigDecimal maxDailyHours,
            @RequestParam(required = false) Boolean accommodation,
            @RequestParam(required = false) Boolean food,
            @RequestParam(defaultValue = "NEWEST") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return jobPostingService.searchOpenJobs(
                search, city, locality, postalCode, category, salaryMin, salaryMax,
                paymentFrequency, minDailyHours, maxDailyHours, accommodation, food, sort, page, size);
    }

    @GetMapping("/{jobId}")
    public JobPostingResponse getJob(@PathVariable UUID jobId) {
        return jobPostingService.getPublicJob(jobId);
    }

    @PostMapping("/{jobId}/applications")
    @ResponseStatus(HttpStatus.CREATED)
    public JobApplicationResponse apply(
            @AuthenticationPrincipal PortalPrincipal principal,
            @PathVariable UUID jobId) {
        return jobApplicationService.apply(principal.getUserId(), jobId);
    }
}
