package ai.saathi.portal.security;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.io.Serializable;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import ai.saathi.portal.entity.AccountStatus;
import ai.saathi.portal.entity.UserAccount;

public class PortalPrincipal implements UserDetails, Serializable {
    private static final long serialVersionUID = 1L;
    private final UUID userId;
    private final String phoneNumber;
    private final String passwordHash;
    private final AccountStatus status;
    private final boolean phoneVerified;
    private final int credentialVersion;
    private final Collection<? extends GrantedAuthority> authorities;

    public PortalPrincipal(UserAccount account) {
        this.userId = account.getId();
        this.phoneNumber = account.getPhoneNumber();
        this.passwordHash = account.getPasswordHash();
        this.status = account.getStatus();
        this.phoneVerified = account.isPhoneVerified();
        this.credentialVersion = account.getCredentialVersion();
        this.authorities = List.of(new SimpleGrantedAuthority("ROLE_" + account.getRole().name()));
    }

    private PortalPrincipal(PortalPrincipal authenticatedPrincipal) {
        this.userId = authenticatedPrincipal.userId;
        this.phoneNumber = null;
        this.passwordHash = null;
        this.status = authenticatedPrincipal.status;
        this.phoneVerified = authenticatedPrincipal.phoneVerified;
        this.credentialVersion = authenticatedPrincipal.credentialVersion;
        this.authorities = authenticatedPrincipal.authorities;
    }

    public PortalPrincipal withoutCredentials() {
        return new PortalPrincipal(this);
    }

    public UUID getUserId() {
        return userId;
    }

    public int getCredentialVersion() {
        return credentialVersion;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return phoneNumber == null ? userId.toString() : phoneNumber;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return status != AccountStatus.SUSPENDED;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return status == AccountStatus.ACTIVE && phoneVerified;
    }
}
