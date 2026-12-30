package ai.saathi.portal.controller;

import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import ai.saathi.portal.dto.UserAccountResponse;
import ai.saathi.portal.dto.AdminHistoryResponse;
import ai.saathi.portal.dto.AccountSuspensionRequest;
import ai.saathi.portal.entity.AccountStatus;
import ai.saathi.portal.entity.UserRole;
import ai.saathi.portal.security.PortalPrincipal;
import ai.saathi.portal.service.UserAccountService;

@RestController
@RequestMapping("/api/v1/admin/users")
@Validated
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {
    private final UserAccountService userAccountService;

    public AdminUserController(UserAccountService userAccountService) {
        this.userAccountService = userAccountService;
    }

    @GetMapping
    public Page<UserAccountResponse> search(
            @RequestParam(required = false) @Size(max = 254) String search,
            @RequestParam(required = false) @Size(max = 24) String phoneNumber,
            @RequestParam(required = false) UserRole role,
            @RequestParam(required = false) AccountStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int size) {
        PageRequest pageRequest = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "createdAt"));
        return userAccountService.search(search == null ? phoneNumber : search, role, status, pageRequest);
    }

    @GetMapping("/{userId}")
    public UserAccountResponse get(@PathVariable UUID userId) {
        return userAccountService.getRequired(userId);
    }

    @GetMapping("/{userId}/history")
    public java.util.List<AdminHistoryResponse> history(@PathVariable UUID userId) {
        return userAccountService.history(userId);
    }

    @PostMapping("/{userId}/suspension")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void suspend(
            @PathVariable UUID userId,
            @Valid @RequestBody AccountSuspensionRequest request,
            @AuthenticationPrincipal PortalPrincipal administrator) {
        userAccountService.suspend(userId, administrator.getUserId(), request.reason());
    }

    @PostMapping("/{userId}/reinstatement")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reinstate(
            @PathVariable UUID userId,
            @Valid @RequestBody AccountSuspensionRequest request,
            @AuthenticationPrincipal PortalPrincipal administrator) {
        userAccountService.reinstate(userId, administrator.getUserId(), request.reason());
    }
}
