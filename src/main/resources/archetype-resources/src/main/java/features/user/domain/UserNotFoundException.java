package ${package}.features.user.domain;

import ${package}.platform.domain.DomainError;
import ${package}.platform.domain.DomainException;

/**
 * Raised when a requested user does not exist or is soft-deleted in the caller's tenant.
 */
public final class UserNotFoundException extends DomainException {

    public UserNotFoundException() {
        super(DomainError.NOT_FOUND, "User was not found");
    }
}
