package ${package}.platform.usecase;

import ${package}.platform.domain.DomainEvent;
import ${package}.platform.domain.DomainEventPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

/**
 * In-process Spring {@link ApplicationEventPublisher} adapter for {@link DomainEventPublisher}.
 *
 * <p>Guaranteed cross-service delivery requires a transactional outbox written in the same DB transaction.</p>
 */
@Component
public class DomainEventDispatcher implements DomainEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(DomainEventDispatcher.class);

    private final ApplicationEventPublisher applicationEventPublisher;

    public DomainEventDispatcher(ApplicationEventPublisher applicationEventPublisher) {
        this.applicationEventPublisher = Objects.requireNonNull(applicationEventPublisher);
    }

    @Override
    public void publish(DomainEvent event) {
        if (event == null) {
            return;
        }
        log.debug("Publishing domain event: type={}, aggregateId={}", event.eventType(), event.aggregateId());
        applicationEventPublisher.publishEvent(event);
    }

    @Override
    public void publishAll(List<DomainEvent> events) {
        if (events == null || events.isEmpty()) {
            return;
        }
        events.forEach(this::publish);
    }
}
