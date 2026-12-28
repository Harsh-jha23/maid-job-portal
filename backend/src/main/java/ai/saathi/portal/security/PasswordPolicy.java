package ai.saathi.portal.security;

import java.nio.charset.StandardCharsets;

import ai.saathi.portal.exception.InvalidRequestException;

public final class PasswordPolicy {
    private PasswordPolicy() {
    }

    public static void validateBcryptInput(String password) {
        if (password == null
                || password.length() < 12
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new InvalidRequestException(
                    "Passwords must be at least 12 characters and no more than 72 UTF-8 bytes.");
        }
    }
}
