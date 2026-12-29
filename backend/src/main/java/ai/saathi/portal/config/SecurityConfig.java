package ai.saathi.portal.config;

import static jakarta.servlet.DispatcherType.ERROR;
import static jakarta.servlet.DispatcherType.FORWARD;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;

import ai.saathi.portal.exception.ApiErrorResponseWriter;
import ai.saathi.portal.repository.UserAccountRepository;
import ai.saathi.portal.security.ActiveSessionValidationFilter;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    HttpSessionCsrfTokenRepository csrfTokenRepository() {
        HttpSessionCsrfTokenRepository repository = new HttpSessionCsrfTokenRepository();
        repository.setHeaderName("X-CSRF-TOKEN");
        return repository;
    }

    @Bean
    SecurityFilterChain apiSecurityFilterChain(
            HttpSecurity http,
            ApiErrorResponseWriter errorResponseWriter,
            UserAccountRepository userAccountRepository,
            SecurityContextRepository securityContextRepository,
            HttpSessionCsrfTokenRepository csrfTokenRepository,
            @Value("${app.openapi.enabled:false}") boolean openApiEnabled,
            @Value("${app.demo.mode:false}") boolean demoMode) throws Exception {
        http
                .csrf(csrf -> csrf.csrfTokenRepository(csrfTokenRepository))
                .securityContext(context -> context
                        .securityContextRepository(securityContextRepository)
                        .requireExplicitSave(true))
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                        .sessionFixation(fixation -> fixation.changeSessionId()))
                .authorizeHttpRequests(authorize -> {
                    authorize
                            .dispatcherTypeMatchers(FORWARD, ERROR).permitAll();
                    authorize
                            .requestMatchers(HttpMethod.GET,
                                    "/api/v1/health",
                                    "/api/v1/auth/csrf",
                                    "/actuator/health",
                                    "/actuator/health/**").permitAll()
                            .requestMatchers(HttpMethod.POST, "/api/v1/auth/sessions").permitAll()
                            .requestMatchers(HttpMethod.GET, "/api/v1/jobs/**").permitAll();
                    if (!demoMode) {
                        authorize
                                .requestMatchers(HttpMethod.POST,
                                        "/api/v1/auth/otp-challenges",
                                        "/api/v1/auth/otp-challenges/*/verify",
                                        "/api/v1/auth/worker-registrations",
                                        "/api/v1/auth/employer-registrations",
                                        "/api/v1/auth/password-recovery")
                                .permitAll();
                    }
                    authorize.requestMatchers(HttpMethod.GET, "/api/v1/private-files/*").permitAll();
                    if (demoMode) {
                        authorize
                                .requestMatchers(HttpMethod.POST, "/api/v1/demo/accounts")
                                .permitAll()
                                .requestMatchers("/api/v1/phone-verification/**").denyAll()
                                .requestMatchers(HttpMethod.POST, "/api/v1/identity-verifications")
                                .denyAll()
                                .requestMatchers(HttpMethod.POST, "/api/v1/identity-verifications/*/evidence")
                                .denyAll()
                                .requestMatchers(HttpMethod.DELETE, "/api/v1/identity-verifications/*/evidence/*")
                                .denyAll()
                                .requestMatchers(HttpMethod.PUT, "/api/v1/worker/profile/photo")
                                .denyAll()
                                .requestMatchers(HttpMethod.POST,
                                        "/api/v1/auth/otp-challenges",
                                        "/api/v1/auth/otp-challenges/*/verify",
                                        "/api/v1/auth/worker-registrations",
                                        "/api/v1/auth/employer-registrations",
                                        "/api/v1/auth/password-recovery")
                                .denyAll();
                    }
                    if (openApiEnabled) {
                        authorize.requestMatchers("/api-docs/**").permitAll();
                    } else {
                        authorize.requestMatchers("/api-docs/**").denyAll();
                    }
                    if (demoMode) {
                        authorize
                                .requestMatchers(HttpMethod.GET,
                                        "/api/v1/admin/statistics",
                                        "/api/v1/admin/verification-requests",
                                        "/api/v1/admin/verification-requests/history/*")
                                .hasRole("ADMIN")
                                .requestMatchers(HttpMethod.POST,
                                        "/api/v1/admin/verification-requests/*/decision")
                                .hasRole("ADMIN")
                                .requestMatchers("/api/v1/admin/**").denyAll();
                    } else {
                        authorize.requestMatchers("/api/v1/admin/**").hasRole("ADMIN");
                    }
                    authorize
                            .requestMatchers("/api/v1/worker/**").hasRole("WORKER")
                            .requestMatchers("/api/v1/employer/**").hasRole("EMPLOYER")
                            .anyRequest().authenticated();
                })
                .requestCache(cache -> cache.disable())
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, exception) ->
                                errorResponseWriter.write(
                                        request,
                                        response,
                                        HttpStatus.UNAUTHORIZED,
                                        "UNAUTHENTICATED",
                                        "Authentication is required."))
                        .accessDeniedHandler((request, response, exception) ->
                                errorResponseWriter.write(
                                        request,
                                        response,
                                        HttpStatus.FORBIDDEN,
                                        "FORBIDDEN",
                                        "You are not allowed to perform this action.")))
                .addFilterAfter(
                        new ActiveSessionValidationFilter(userAccountRepository, errorResponseWriter),
                        SecurityContextHolderFilter.class);

        return http.build();
    }
}
