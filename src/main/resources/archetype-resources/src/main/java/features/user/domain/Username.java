package ${package}.features.user.domain;

import ${package}.platform.domain.InvalidValueException;

import java.util.regex.Pattern;

/**
 * Validated login handle (3-50 ASCII letters, digits, underscores, or hyphens).
 */
public record Username(String value) {

    private static final Pattern PATTERN = Pattern.compile("\\A[A-Za-z0-9_-]{3,50}\\z");

    public Username {
        if (value == null || value.isBlank()) {
            throw new InvalidValueException("Username must not be blank");
        }
        value = value.trim();
        if (!PATTERN.matcher(value).matches()) {
            throw new InvalidValueException("Username must be 3-50 letters, digits, underscores, or hyphens");
        }
    }
}
