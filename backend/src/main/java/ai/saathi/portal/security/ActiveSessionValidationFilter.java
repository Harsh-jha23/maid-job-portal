package ai.saathi.portal.security;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import ai.saathi.portal.entity.AccountStatus;
import ai.saathi.portal.exception.ApiErrorResponseWriter;
import ai.saathi.portal.repository.UserAccountRepository;

public class ActiveSessionValidationFilter extends OncePerRequestFilter {
    private final UserAccountRepository userAccountRepository;
    private final ApiErrorResponseWriter errorResponseWriter;

    public ActiveSessionValidationFilter(
            UserAccountRepository userAccountRepository,
            ApiErrorResponseWriter errorResponseWriter) {
        this.userAccountRepository = userAccountRepository;
        this.errorResponseWriter = errorResponseWriter;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null
                && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof PortalPrincipal principal
                && !userAccountRepository.existsByIdAndStatusAndPhoneVerifiedAndCredentialVersion(
                        principal.getUserId(),
                        AccountStatus.ACTIVE,
                        true,
                        principal.getCredentialVersion())) {
            var session = request.getSession(false);
            if (session != null) {
                session.invalidate();
            }
            SecurityContextHolder.clearContext();
            errorResponseWriter.write(
                    request,
                    response,
                    HttpStatus.UNAUTHORIZED,
                    "SESSION_EXPIRED",
                    "Your session is no longer valid. Sign in again.");
            return;
        }
        filterChain.doFilter(request, response);
    }
}
