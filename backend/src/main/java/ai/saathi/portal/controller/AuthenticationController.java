package ai.saathi.portal.controller;

import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import ai.saathi.portal.dto.EmployerRegistrationRequest;
import ai.saathi.portal.dto.CsrfTokenResponse;
import ai.saathi.portal.dto.LoginRequest;
import ai.saathi.portal.dto.OtpChallengeRequest;
import ai.saathi.portal.dto.OtpChallengeResponse;
import ai.saathi.portal.dto.OtpVerificationRequest;
import ai.saathi.portal.dto.OtpVerificationResponse;
import ai.saathi.portal.dto.PasswordChangeRequest;
import ai.saathi.portal.dto.PasswordRecoveryRequest;
import ai.saathi.portal.dto.SessionResponse;
import ai.saathi.portal.dto.WorkerRegistrationRequest;
import ai.saathi.portal.security.PortalPrincipal;
import ai.saathi.portal.service.AuthenticationService;
import ai.saathi.portal.service.OtpService;
import ai.saathi.portal.service.RegistrationService;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthenticationController {
    private final OtpService otpService;
    private final RegistrationService registrationService;
    private final AuthenticationService authenticationService;

    public AuthenticationController(
            OtpService otpService,
            RegistrationService registrationService,
            AuthenticationService authenticationService) {
        this.otpService = otpService;
        this.registrationService = registrationService;
        this.authenticationService = authenticationService;
    }

    @GetMapping("/csrf")
    public CsrfTokenResponse csrf(CsrfToken csrfToken, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return new CsrfTokenResponse(csrfToken.getToken(), csrfToken.getHeaderName());
    }

    @PostMapping("/otp-challenges")
    @ResponseStatus(HttpStatus.CREATED)
    public OtpChallengeResponse requestOtp(
            @Valid @RequestBody OtpChallengeRequest request,
            HttpServletRequest servletRequest) {
        return otpService.requestChallenge(request, servletRequest.getRemoteAddr());
    }

    @PostMapping("/otp-challenges/{challengeId}/verify")
    public OtpVerificationResponse verifyOtp(
            @PathVariable UUID challengeId,
            @Valid @RequestBody OtpVerificationRequest request,
            HttpServletRequest servletRequest) {
        return otpService.verifyChallenge(
                challengeId,
                request.code(),
                servletRequest.getRemoteAddr());
    }

    @PostMapping("/worker-registrations")
    @ResponseStatus(HttpStatus.CREATED)
    public SessionResponse registerWorker(@Valid @RequestBody WorkerRegistrationRequest request) {
        return registrationService.registerWorker(request);
    }

    @PostMapping("/employer-registrations")
    @ResponseStatus(HttpStatus.CREATED)
    public SessionResponse registerEmployer(@Valid @RequestBody EmployerRegistrationRequest request) {
        return registrationService.registerEmployer(request);
    }

    @PostMapping("/sessions")
    public SessionResponse login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse) {
        return authenticationService.login(
                request,
                servletRequest.getRemoteAddr(),
                servletRequest,
                servletResponse);
    }

    @GetMapping("/session")
    public SessionResponse currentSession(@AuthenticationPrincipal PortalPrincipal principal) {
        return authenticationService.currentSession(principal);
    }

    @DeleteMapping("/session")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest request, HttpServletResponse response) {
        authenticationService.logout(request, response);
    }

    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(
            @AuthenticationPrincipal PortalPrincipal principal,
            @Valid @RequestBody PasswordChangeRequest request,
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse) {
        authenticationService.changePassword(principal, request, servletRequest, servletResponse);
    }

    @PostMapping("/password-recovery")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void recoverPassword(
            @Valid @RequestBody PasswordRecoveryRequest request,
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse) {
        authenticationService.recoverPassword(request, servletRequest, servletResponse);
    }
}
