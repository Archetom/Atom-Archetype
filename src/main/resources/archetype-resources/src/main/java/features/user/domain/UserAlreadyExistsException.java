package ${package}.features.user.domain;

import ${package}.platform.domain.DomainError;
import ${package}.platform.domain.DomainException;

/**
 * Raised when a tenant-scoped username or email uniqueness invariant is violated.
 */
public final class UserAlreadyExistsException extends DomainException {

    public UserAlreadyExistsException(String message) {
        super(DomainError.ALREADY_EXISTS, message);
    }

    public static UserAlreadyExistsException usernameExists() {
        return new UserAlreadyExistsException("Username already exists");
    }

    public static UserAlreadyExistsException emailExists() {
        return new UserAlreadyExistsException("Email already exists");
    }
}
