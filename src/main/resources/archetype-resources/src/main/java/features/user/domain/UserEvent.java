package ${package}.features.user.domain;

import ${package}.platform.domain.DomainEvent;
import ${package}.platform.domain.TenantId;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Sealed hierarchy of domain events emitted by the {@link User} aggregate.
 */
public sealed interface UserEvent extends DomainEvent
        permits UserEvent.UserCreatedEvent, UserEvent.UserStatusChangedEvent {

    TenantId tenantId();

    record UserCreatedEvent(
            String eventId,
            TenantId tenantId,
            String username,
            String email,
            Instant occurredAt
    ) implements UserEvent {

        public UserCreatedEvent {
            Objects.requireNonNull(eventId, "eventId must not be null");
            Objects.requireNonNull(tenantId, "tenantId must not be null");
            Objects.requireNonNull(username, "username must not be null");
            Objects.requireNonNull(email, "email must not be null");
            Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        }

        public static UserCreatedEvent of(TenantId tenantId, Username username, Email email) {
            return new UserCreatedEvent(
                    UUID.randomUUID().toString(),
                    tenantId,
                    username.value(),
                    email.value(),
                    Instant.now());
        }

        @Override
        public String eventType() {
            return "user.created";
        }

        @Override
        public String aggregateId() {
            return username;
        }
    }

    record UserStatusChangedEvent(
            String eventId,
            TenantId tenantId,
            Long userId,
            UserStatus previousStatus,
            UserStatus currentStatus,
            String reason,
            Instant occurredAt
    ) implements UserEvent {

        public UserStatusChangedEvent {
            Objects.requireNonNull(eventId, "eventId must not be null");
            Objects.requireNonNull(tenantId, "tenantId must not be null");
            Objects.requireNonNull(previousStatus, "previousStatus must not be null");
            Objects.requireNonNull(currentStatus, "currentStatus must not be null");
            Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        }

        public static UserStatusChangedEvent of(
                TenantId tenantId,
                UserId userId,
                UserStatus previous,
                UserStatus current,
                String reason
        ) {
            return new UserStatusChangedEvent(
                    UUID.randomUUID().toString(),
                    tenantId,
                    userId != null ? userId.value() : null,
                    previous,
                    current,
                    reason,
                    Instant.now());
        }

        @Override
        public String eventType() {
            return "user.status_changed";
        }

        @Override
        public String aggregateId() {
            return userId != null ? Long.toString(userId) : "unpersisted";
        }
    }
}
