package ${package}.platform.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Base class for domain aggregate roots with optimistic-lock version tracking
 * and in-memory domain event collection.
 */
public abstract class AggregateRoot<ID> {

    private final List<DomainEvent> domainEvents = new ArrayList<>();
    private Long version = 0L;

    public abstract ID getId();

    public List<DomainEvent> getDomainEvents() {
        return Collections.unmodifiableList(domainEvents);
    }

    /**
     * Atomically copies and clears pending domain events for post-commit dispatch.
     */
    public List<DomainEvent> pullDomainEvents() {
        List<DomainEvent> snapshot = List.copyOf(domainEvents);
        domainEvents.clear();
        return snapshot;
    }

    public void clearDomainEvents() {
        domainEvents.clear();
    }

    protected void addDomainEvent(DomainEvent event) {
        if (event != null) {
            domainEvents.add(event);
        }
    }

    public boolean hasDomainEvents() {
        return !domainEvents.isEmpty();
    }

    public Long getVersion() {
        return version;
    }

    /**
     * Restores the persisted version without raising domain events.
     */
    protected void restoreVersion(Long version) {
        this.version = version == null ? 0L : version;
    }
}
