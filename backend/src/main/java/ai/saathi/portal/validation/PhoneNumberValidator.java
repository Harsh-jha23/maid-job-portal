package ai.saathi.portal.validation;

import java.util.regex.Pattern;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class PhoneNumberValidator implements ConstraintValidator<PhoneNumber, String> {
    private static final Pattern ALLOWED_FORMAT = Pattern.compile("^\\+?[0-9 ()-]{10,18}$");

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null || value.isBlank()) {
            return true;
        }
        long digitCount = value.chars().filter(Character::isDigit).count();
        return digitCount >= 10 && ALLOWED_FORMAT.matcher(value).matches();
    }
}
