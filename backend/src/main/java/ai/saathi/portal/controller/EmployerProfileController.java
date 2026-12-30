package ai.saathi.portal.controller;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import ai.saathi.portal.dto.EmployerProfileRequest;
import ai.saathi.portal.dto.EmployerProfileResponse;
import ai.saathi.portal.security.PortalPrincipal;
import ai.saathi.portal.service.EmployerProfileService;

@RestController
@RequestMapping("/api/v1/employer/profile")
public class EmployerProfileController {
    private final EmployerProfileService employerProfileService;

    public EmployerProfileController(EmployerProfileService employerProfileService) {
        this.employerProfileService = employerProfileService;
    }

    @GetMapping
    public EmployerProfileResponse getMyProfile(@AuthenticationPrincipal PortalPrincipal principal) {
        return employerProfileService.getRequired(principal.getUserId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EmployerProfileResponse createMyProfile(
            @AuthenticationPrincipal PortalPrincipal principal,
            @Valid @RequestBody EmployerProfileRequest request) {
        return employerProfileService.createProfile(principal.getUserId(), request);
    }

    @PutMapping
    public EmployerProfileResponse updateMyProfile(
            @AuthenticationPrincipal PortalPrincipal principal,
            @Valid @RequestBody EmployerProfileRequest request) {
        return employerProfileService.updateProfile(principal.getUserId(), request);
    }
}
