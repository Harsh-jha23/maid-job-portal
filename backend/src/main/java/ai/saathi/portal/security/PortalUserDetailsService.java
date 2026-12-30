package ai.saathi.portal.security;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ai.saathi.portal.repository.UserAccountRepository;

@Service
public class PortalUserDetailsService implements UserDetailsService {
    private final UserAccountRepository userAccountRepository;

    public PortalUserDetailsService(UserAccountRepository userAccountRepository) {
        this.userAccountRepository = userAccountRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String phoneNumber) throws UsernameNotFoundException {
        return userAccountRepository.findByPhoneNumber(phoneNumber)
                .map(PortalPrincipal::new)
                .orElseThrow(() -> new UsernameNotFoundException("Invalid phone number or password."));
    }
}
