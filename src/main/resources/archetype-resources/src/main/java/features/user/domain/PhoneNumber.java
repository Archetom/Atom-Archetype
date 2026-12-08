package ${package}.features.user.domain;

import ${package}.platform.domain.InvalidValueException;

import java.util.regex.Pattern;

/**
 * Validated E.164 phone number with PII-safe string representation.
 */
public record PhoneNumber(String value) {

    private static final Pattern PATTERN = Pattern.compile("\\A\\+[1-9]\\d{7,14}\\z");

    public PhoneNumber {
        if (value == null || value.isBlank()) {
            throw new InvalidValueException("Phone number must not be blank");
        }
        value = value.trim();
        if (!PATTERN.matcher(value).matches()) {
            throw new InvalidValueException("Phone number must use E.164 format (e.g. +8613800138000)");
        }
    }

    public String masked() {
        return mask(value);
    }

    public static String mask(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        if (raw.length() > 8) {
            int prefix = 4;
            int suffix = 4;
            return raw.substring(0, prefix)
                    + "*".repeat(raw.length() - prefix - suffix)
                    + raw.substring(raw.length() - suffix);
        }
        return "[REDACTED]";
    }

    @Override
    public String toString() {
        return masked();
    }
}
