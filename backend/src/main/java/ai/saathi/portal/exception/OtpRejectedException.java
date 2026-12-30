package ai.saathi.portal.exception;

public class OtpRejectedException extends RuntimeException {
    public OtpRejectedException() {
        super("The code is invalid, expired, or has already been used.");
    }
}
