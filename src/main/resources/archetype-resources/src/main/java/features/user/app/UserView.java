package ${package}.features.user.app;

import ${package}.features.user.domain.User;
import ${package}.features.user.domain.UserStatus;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Tenant-safe, PII-masked read representation of a {@link User}.
 *
 * <p>Deliberately omits {@code tenantId} and {@code passwordHash}, and exposes only
 * {@code maskedPhoneNumber}.</p>
 */
public record UserView(
        Long id,
        String username,
        String email,
        String maskedPhoneNumber,
        String realName,
        String status,
        String statusName,
        boolean active,
        String externalId,
        boolean externalUser,
        boolean admin,
        LocalDateTime createdTime,
        LocalDateTime updatedTime
) {

    public static UserView from(User user) {
        Objects.requireNonNull(user, "user must not be null");
        UserStatus currentStatus = user.getStatus();
        return new UserView(
                user.getId() != null ? user.getId().value() : null,
                user.getUsername() != null ? user.getUsername().value() : null,
                user.getEmail() != null ? user.getEmail().value() : null,
                user.getPhoneNumber() != null ? user.getPhoneNumber().masked() : null,
                user.getRealName(),
                currentStatus != null ? currentStatus.code() : null,
                currentStatus != null ? currentStatus.displayName() : null,
                currentStatus == UserStatus.ACTIVE,
                user.getExternalId(),
                user.isExternalUser(),
                user.isAdmin(),
                user.getCreatedTime(),
                user.getUpdatedTime());
    }
}
