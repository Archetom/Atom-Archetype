package ${package}.features.user.app;

import ${package}.features.user.domain.UserEvent;

/**
 * Output port for side-effect notifications triggered by committed user events.
 */
public interface UserNotificationPort {

    void notifyUserCreated(UserEvent.UserCreatedEvent event);

    void notifyUserStatusChanged(UserEvent.UserStatusChangedEvent event);
}
