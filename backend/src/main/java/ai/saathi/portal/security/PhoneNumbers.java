package ai.saathi.portal.security;

public final class PhoneNumbers {
    private PhoneNumbers() {
    }

    public static String normalize(String value) {
        String trimmed = value.trim();
        String digits = trimmed.replaceAll("\\D", "");
        return trimmed.startsWith("+") ? "+" + digits : digits;
    }
}
