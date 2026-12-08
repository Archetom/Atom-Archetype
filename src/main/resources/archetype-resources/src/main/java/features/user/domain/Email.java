package ${package}.features.user.domain;

import ${package}.platform.domain.InvalidValueException;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Validated, normalized email address (up to 254 characters).
 */
public record Email(String value) {

    private static final int MAX_LENGTH = 254;
    private static final Pattern PATTERN = Pattern.compile(
            "\\A[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,63}\\z");

    public Email {
        if (value == null || value.isBlank()) {
            throw new InvalidValueException("Email must not be blank");
        }
        value = value.trim().toLowerCase(Locale.ROOT);
        if (value.length() > MAX_LENGTH || !PATTERN.matcher(value).matches()) {
            throw new InvalidValueException("Email format is invalid");
        }
    }
}
