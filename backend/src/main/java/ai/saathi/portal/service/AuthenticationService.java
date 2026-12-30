package ai.saathi.portal.service;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ai.saathi.portal.dto.LoginRequest;
import ai.saathi.portal.dto.PasswordChangeRequest;
import ai.saathi.portal.dto.PasswordRecoveryRequest;
import ai.saathi.portal.dto.SessionResponse;
import ai.saathi.portal.entity.OtpPurpose;
import ai.saathi.portal.entity.UserAccount;
import ai.saathi.portal.exception.AuthenticationFailedException;
import ai.saathi.portal.exception.InvalidRequestException;
import ai.saathi.portal.exception.ResourceNotFoundException;
import ai.saathi.portal.mapper.UserAccountMapper;
import ai.saathi.portal.repository.UserAccountRepository;
import ai.saathi.portal.security.PasswordPolicy;
import ai.saathi.portal.security.PhoneNumbers;
import ai.saathi.portal.security.PortalPrincipal;

@Service
public class AuthenticationService {
    private static final Logger LOGGER = LoggerFactory.getLogger(AuthenticationService.class);

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final HttpSessionCsrfTokenRepository csrfTokenRepository;
    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserAccountMapper userAccountMapper;
    private final RateLimitService rateLimitService;
    private final OtpService otpService;

    public AuthenticationService(
            AuthenticationManager authenticationManager,
            SecurityContextRepository securityContextRepository,
            HttpSessionCsrfTokenRepository csrfTokenRepository,
            UserAccountRepository userAccountRepository,
            PasswordEncoder passwordEncoder,
            UserAccountMapper userAccountMapper,
            RateLimitService rateLimitService,
            OtpService otpService) {
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.csrfTokenRepository = csrfTokenRepository;
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.userAccountMapper = userAccountMapper;
        this.rateLimitService = rateLimitService;
        this.otpService = otpService;
    }

    public SessionResponse login(
            LoginRequest request,
            String remoteAddress,
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse) {
        String phoneNumber = PhoneNumbers.normalize(request.phoneNumber());
        rateLimitService.assertLoginAllowed(phoneNumber, remoteAddress);
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(phoneNumber, request.password()));
        } catch (AuthenticationException exception) {
            rateLimitService.recordLoginFailure(phoneNumber, remoteAddress);
            LOGGER.atWarn().addKeyValue("event", "auth.login.failure")
                    .log("Authentication failed");
            throw new AuthenticationFailedException();
        }

        if (!(authentication.getPrincipal() instanceof PortalPrincipal principal)
                || !authentication.getAuthorities().stream()
                        .anyMatch(authority -> authority.getAuthority()
                                .equals("ROLE_" + request.role().name()))) {
            rateLimitService.recordLoginFailure(phoneNumber, remoteAddress);
            LOGGER.atWarn().addKeyValue("event", "auth.login.failure")
                    .log("Authentication failed");
            SecurityContextHolder.clearContext();
            throw new AuthenticationFailedException();
        }

        servletRequest.getSession(true);
        servletRequest.changeSessionId();
        PortalPrincipal sessionPrincipal = principal.withoutCredentials();
        var sessionAuthentication = UsernamePasswordAuthenticationToken.authenticated(
                sessionPrincipal,
                null,
                authentication.getAuthorities());
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(sessionAuthentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, servletRequest, servletResponse);
        csrfTokenRepository.saveToken(null, servletRequest, servletResponse);

        return userAccountRepository.findById(principal.getUserId())
                .map(userAccountMapper::toSessionResponse)
                .orElseThrow(AuthenticationFailedException::new);
    }

    @Transactional(readOnly = true)
    public SessionResponse currentSession(PortalPrincipal principal) {
        return userAccountRepository.findById(principal.getUserId())
                .map(userAccountMapper::toSessionResponse)
                .orElseThrow(() -> new ResourceNotFoundException("The account was not found."));
    }

    public void logout(HttpServletRequest request, HttpServletResponse response) {
        csrfTokenRepository.saveToken(null, request, response);
        var session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
    }

    @Transactional
    public void changePassword(
            PortalPrincipal principal,
            PasswordChangeRequest request,
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse) {
        PasswordPolicy.validateBcryptInput(request.newPassword());
        UserAccount account = userAccountRepository.findById(principal.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("The account was not found."));
        if (!passwordEncoder.matches(request.currentPassword(), account.getPasswordHash())) {
            throw new InvalidRequestException("The current password is incorrect.");
        }
        if (passwordEncoder.matches(request.newPassword(), account.getPasswordHash())) {
            throw new InvalidRequestException("Choose a password different from your current password.");
        }
        account.changePassword(passwordEncoder.encode(request.newPassword()));
        invalidateCurrentSession(servletRequest, servletResponse);
    }

    @Transactional
    public void recoverPassword(
            PasswordRecoveryRequest request,
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse) {
        PasswordPolicy.validateBcryptInput(request.newPassword());
        String phoneNumber = otpService.consumeGrant(
                request.verificationGrant(),
                OtpPurpose.PASSWORD_RECOVERY);
        UserAccount account = userAccountRepository.findByPhoneNumber(phoneNumber)
                .orElseThrow(AuthenticationFailedException::new);
        account.changePassword(passwordEncoder.encode(request.newPassword()));
        invalidateCurrentSession(servletRequest, servletResponse);
    }

    private void invalidateCurrentSession(HttpServletRequest request, HttpServletResponse response) {
        csrfTokenRepository.saveToken(null, request, response);
        var session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
    }
}
