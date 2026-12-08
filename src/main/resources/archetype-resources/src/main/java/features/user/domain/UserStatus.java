package ${package}.features.user.domain;

import ${package}.platform.domain.InvalidValueException;

import java.util.Locale;

/**
 * Lifecycle states of a {@link User}.
 *
 * <p>{@link #DELETED} is the single authoritative soft-delete representation; no separate
 * {@code deleted_time} column is used.</p>
 */
public enum UserStatus {

    ACTIVE("ACTIVE", "Active"),
    INACTIVE("INACTIVE", "Inactive"),
    LOCKED("LOCKED", "Locked"),
    DELETED("DELETED", "Deleted");

    private final String code;
    private final String displayName;

    UserStatus(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    public String code() {
        return code;
    }

    public String displayName() {
        return displayName;
    }

    public static UserStatus fromCode(String rawCode) {
        if (rawCode == null || rawCode.isBlank()) {
            throw new InvalidValueException("User status must not be blank");
        }
        String normalized = rawCode.trim().toUpperCase(Locale.ROOT);
        for (UserStatus candidate : values()) {
            if (candidate.code.equals(normalized)) {
                return candidate;
            }
        }
        throw new InvalidValueException("Unknown user status: " + rawCode);
    }
}
