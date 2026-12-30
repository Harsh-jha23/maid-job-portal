package ai.saathi.portal.mapper;

import org.springframework.stereotype.Component;

import ai.saathi.portal.dto.UserAccountResponse;
import ai.saathi.portal.dto.SessionResponse;
import ai.saathi.portal.entity.UserAccount;

@Component
public class UserAccountMapper {
    public UserAccountResponse toResponse(UserAccount account) {
        return toResponse(account, null);
    }

    public UserAccountResponse toResponse(UserAccount account, String displayName) {
        return new UserAccountResponse(
                account.getId(),
                displayName,
                maskPhoneNumber(account.getPhoneNumber()),
                account.getRole(),
                account.getStatus(),
                account.isPhoneVerified(),
                account.getCreatedAt(),
                account.getUpdatedAt());
    }

    public SessionResponse toSessionResponse(UserAccount account) {
        return new SessionResponse(
                account.getId(),
                maskPhoneNumber(account.getPhoneNumber()),
                account.getRole(),
                account.getStatus(),
                account.isPhoneVerified(),
                account.getCreatedAt());
    }

    private String maskPhoneNumber(String phoneNumber) {
        String digits = phoneNumber.replaceAll("\\D", "");
        String lastFour = digits.length() <= 4 ? digits : digits.substring(digits.length() - 4);
        return "••••••" + lastFour;
    }
}
