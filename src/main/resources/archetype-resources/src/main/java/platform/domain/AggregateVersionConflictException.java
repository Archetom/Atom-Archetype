package ${package}.platform.domain;

/**
 * Raised when an optimistic-lock version check rejects a stale aggregate write.
 */
public final class AggregateVersionConflictException extends DomainException {

    public AggregateVersionConflictException() {
        super(DomainError.VERSION_CONFLICT, "Resource was modified concurrently");
    }
}
