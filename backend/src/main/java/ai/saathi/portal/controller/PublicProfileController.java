package ai.saathi.portal.controller;

import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import ai.saathi.portal.dto.EmployerPublicProfileResponse;
import ai.saathi.portal.dto.WorkerPublicProfileResponse;
import ai.saathi.portal.service.EmployerProfileService;
import ai.saathi.portal.service.WorkerPhotoService;
import ai.saathi.portal.service.WorkerProfileService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

@RestController
@RequestMapping("/api/v1/public/profiles")
public class PublicProfileController {
    private final WorkerProfileService workerProfileService;
    private final EmployerProfileService employerProfileService;
    private final WorkerPhotoService workerPhotoService;

    public PublicProfileController(
            WorkerProfileService workerProfileService,
            EmployerProfileService employerProfileService,
            WorkerPhotoService workerPhotoService) {
        this.workerProfileService = workerProfileService;
        this.employerProfileService = employerProfileService;
        this.workerPhotoService = workerPhotoService;
    }

    @GetMapping("/workers/{profileId}")
    @PreAuthorize("hasRole('EMPLOYER')")
    public WorkerPublicProfileResponse worker(@PathVariable UUID profileId) {
        return workerProfileService.getPublic(profileId);
    }

    @GetMapping("/employers/{profileId}")
    @PreAuthorize("hasRole('WORKER')")
    public EmployerPublicProfileResponse employer(@PathVariable UUID profileId) {
        return employerProfileService.getPublic(profileId);
    }

    @GetMapping("/workers/{profileId}/photo")
    @PreAuthorize("hasRole('EMPLOYER')")
    public ResponseEntity<byte[]> workerPhoto(@PathVariable UUID profileId) throws java.io.IOException {
        WorkerPhotoService.PhotoContent photo = workerPhotoService.getVisibleToEmployer(profileId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType(photo.contentType()))
                .body(photo.bytes());
    }
}
