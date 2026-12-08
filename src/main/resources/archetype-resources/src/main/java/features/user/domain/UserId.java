package ${package}.features.user.domain;

import ${package}.platform.domain.InvalidValueException;

/**
 * Positive user aggregate identifier.
 */
public record UserId(long value) {

    public UserId {
        if (value <= 0) {
            throw new InvalidValueException("User ID must be positive");
        }
    }

    public static UserId of(Long rawId) {
        if (rawId == null || rawId <= 0) {
            throw new InvalidValueException("User ID must be positive");
        }
        return new UserId(rawId);
    }
}
