package ${package}.platform.domain;

import java.util.List;

/**
 * Output port for dispatching domain events after a transaction commits.
 */
public interface DomainEventPublisher {

    void publish(DomainEvent event);

    void publishAll(List<DomainEvent> events);
}
