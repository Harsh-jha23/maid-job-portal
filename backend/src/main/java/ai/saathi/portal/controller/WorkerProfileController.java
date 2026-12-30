package ai.saathi.portal.controller;

import java.io.IOException;

import jakarta.validation.Valid;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import ai.saathi.portal.dto.WorkerProfileRequest;
import ai.saathi.portal.dto.WorkerProfileResponse;
import ai.saathi.portal.security.PortalPrincipal;
import ai.saathi.portal.service.WorkerPhotoService;
import ai.saathi.portal.service.WorkerProfileService;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/worker/profile")
public class WorkerProfileController {
    private final WorkerProfileService workerProfileService;
    private final WorkerPhotoService workerPhotoService;

    public WorkerProfileController(
            WorkerProfileService workerProfileService,
            WorkerPhotoService workerPhotoService) {
        this.workerProfileService = workerProfileService;
        this.workerPhotoService = workerPhotoService;
    }

    @GetMapping
    public WorkerProfileResponse getMyProfile(@AuthenticationPrincipal PortalPrincipal principal) {
        return workerProfileService.getRequired(principal.getUserId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public WorkerProfileResponse createMyProfile(
            @AuthenticationPrincipal PortalPrincipal principal,
            @Valid @RequestBody WorkerProfileRequest request) {
        return workerProfileService.createProfile(principal.getUserId(), request);
    }

    @PutMapping
    public WorkerProfileResponse updateMyProfile(
            @AuthenticationPrincipal PortalPrincipal principal,
            @Valid @RequestBody WorkerProfileRequest request) {
        return workerProfileService.updateProfile(principal.getUserId(), request);
    }

    @GetMapping("/photo")
    public ResponseEntity<byte[]> getMyPhoto(@AuthenticationPrincipal PortalPrincipal principal)
            throws IOException {
        WorkerPhotoService.PhotoContent photo = workerPhotoService.getMine(principal.getUserId());
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType(photo.contentType()))
                .body(photo.bytes());
    }

    @PutMapping("/photo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void uploadPhoto(
            @AuthenticationPrincipal PortalPrincipal principal,
            @RequestParam("file") MultipartFile file) throws IOException {
        workerPhotoService.upload(principal.getUserId(), file);
    }

    @DeleteMapping("/photo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePhoto(@AuthenticationPrincipal PortalPrincipal principal) throws IOException {
        workerPhotoService.delete(principal.getUserId());
    }
}
