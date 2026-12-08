package ${package}.platform.domain;

import java.util.Objects;

/**
 * Base exception for expected domain rule or invariant rejections.
 */
public class DomainException extends RuntimeException {

    private final DomainError error;

    public DomainException(DomainError error, String message) {
        super(Objects.requireNonNull(message, "message must not be null"));
        this.error = Objects.requireNonNull(error, "error must not be null");
    }

    public DomainException(DomainError error, String message, Throwable cause) {
        super(Objects.requireNonNull(message, "message must not be null"), cause);
        this.error = Objects.requireNonNull(error, "error must not be null");
    }

    public DomainError error() {
        return error;
    }
}
