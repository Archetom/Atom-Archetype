package ${package}.platform.domain;

/**
 * Raised when a value object rejects caller-supplied input.
 *
 * <p>Maps to {@code PARAMETER_INVALID} (HTTP 400). Programming errors and broken internal
 * invariants must use {@link IllegalArgumentException} or {@link IllegalStateException} instead,
 * which map to HTTP 500.</p>
 */
public class InvalidValueException extends DomainException {

    public InvalidValueException(String message) {
        super(DomainError.INVALID_VALUE, message);
    }
}
