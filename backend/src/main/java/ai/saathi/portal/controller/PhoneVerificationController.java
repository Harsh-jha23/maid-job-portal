package ai.saathi.portal.controller;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import ai.saathi.portal.dto.OtpChallengeResponse;
import ai.saathi.portal.dto.PhoneVerificationCodeRequest;
import ai.saathi.portal.dto.PhoneVerificationRequest;
import ai.saathi.portal.dto.PhoneVerificationResponse;
import ai.saathi.portal.security.PortalPrincipal;
import ai.saathi.portal.service.PhoneVerificationService;
import jakarta.servlet.http.HttpServletRequest;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/phone-verification")
@PreAuthorize("hasAnyRole('WORKER','EMPLOYER')")
public class PhoneVerificationController {
    private final PhoneVerificationService phoneVerificationService;

    public PhoneVerificationController(PhoneVerificationService phoneVerificationService) {
        this.phoneVerificationService = phoneVerificationService;
    }

    @PostMapping("/challenges")
    public OtpChallengeResponse request(
            @AuthenticationPrincipal PortalPrincipal principal,
            @Valid @RequestBody PhoneVerificationRequest request,
            HttpServletRequest servletRequest) {
        return phoneVerificationService.request(
                principal.getUserId(),
                request.phoneNumber(),
                servletRequest.getRemoteAddr());
    }

    @PostMapping("/challenges/{challengeId}/verify")
    public PhoneVerificationResponse verify(
            @AuthenticationPrincipal PortalPrincipal principal,
            @PathVariable UUID challengeId,
            @Valid @RequestBody PhoneVerificationCodeRequest request,
            HttpServletRequest servletRequest) {
        String verifiedPhone = phoneVerificationService.verify(
                principal.getUserId(),
                challengeId,
                request.code(),
                servletRequest.getRemoteAddr());
        return new PhoneVerificationResponse(verifiedPhone, true);
    }
}
