package ${package}.features.user.domain;

import ${package}.platform.domain.DomainError;
import ${package}.platform.domain.DomainException;

/**
 * Raised when a {@link User} invariant or lifecycle transition is violated.
 */
public class UserDomainException extends DomainException {

    public UserDomainException(String message) {
        super(DomainError.RULE_VIOLATION, message);
    }
}
