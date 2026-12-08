package ${package}.features.user.app;

import ${package}.features.user.domain.UserEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Asynchronous listener consuming committed {@link UserEvent} facts.
 */
@Component
public class UserEventHandler {

    private static final Logger log = LoggerFactory.getLogger(UserEventHandler.class);

    private final ObjectProvider<UserNotificationPort> notificationPort;

    public UserEventHandler(ObjectProvider<UserNotificationPort> notificationPort) {
        this.notificationPort = notificationPort;
    }

    @Async
    @EventListener
    public void onUserCreated(UserEvent.UserCreatedEvent event) {
        UserNotificationPort port = notificationPort.getIfAvailable();
        if (port != null) {
            port.notifyUserCreated(event);
        } else {
            log.debug("No UserNotificationPort configured; skipping user.created notification");
        }
    }

    @Async
    @EventListener
    public void onUserStatusChanged(UserEvent.UserStatusChangedEvent event) {
        UserNotificationPort port = notificationPort.getIfAvailable();
        if (port != null) {
            port.notifyUserStatusChanged(event);
        } else {
            log.debug("No UserNotificationPort configured; skipping user.status_changed notification");
        }
    }
}
