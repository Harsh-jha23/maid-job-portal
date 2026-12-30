package ai.saathi.portal.exception;

public class AuthenticationFailedException extends RuntimeException {
    public AuthenticationFailedException() {
        super("Invalid phone number, password, or account role.");
    }
}
