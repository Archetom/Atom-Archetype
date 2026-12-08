package ${package}.platform.domain;

/**
 * Stable domain failure categories independent of transport or framework status codes.
 */
public enum DomainError {
    /** A value object rejected caller-supplied input. */
    INVALID_VALUE,
    /** An aggregate or domain policy rejected an illegal business transition. */
    RULE_VIOLATION,
    /** The requested aggregate does not exist in the caller's tenant scope. */
    NOT_FOUND,
    /** A domain uniqueness invariant was violated. */
    ALREADY_EXISTS,
    /** Optimistic locking detected a concurrent modification. */
    VERSION_CONFLICT
}
