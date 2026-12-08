package ${package}.features.user.adapter;

import ${package}.features.user.app.UserNotificationPort;
import ${package}.features.user.domain.UserEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Non-production notification adapter logging committed user events without PII.
 */
@Component
@Profile("!prod")
class LoggingUserNotificationAdapter implements UserNotificationPort {

    private static final Logger log = LoggerFactory.getLogger(LoggingUserNotificationAdapter.class);

    @Override
    public void notifyUserCreated(UserEvent.UserCreatedEvent event) {
        log.info("User created notification (non-prod): eventId={}, tenantId={}",
                event.eventId(), event.tenantId().value());
    }

    @Override
    public void notifyUserStatusChanged(UserEvent.UserStatusChangedEvent event) {
        log.info("User status notification (non-prod): eventId={}, tenantId={}, userId={}, status={}",
                event.eventId(), event.tenantId().value(), event.userId(), event.currentStatus().code());
    }
}
