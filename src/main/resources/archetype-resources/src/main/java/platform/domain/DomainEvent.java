package ${package}.platform.domain;

import java.time.Instant;

/**
 * Immutable fact raised by an aggregate when a business state transition occurs.
 */
public interface DomainEvent {

    String eventId();

    String eventType();

    String aggregateId();

    Instant occurredAt();
}
