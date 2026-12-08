package ${package}.features.user.domain;

import ${package}.platform.domain.AggregateRoot;
import ${package}.platform.domain.InvalidValueException;
import ${package}.platform.domain.TenantId;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Objects;

/**
 * Tenant-scoped User aggregate root with explicit factory creation, named snapshot reconstruction,
 * optimistic locking, and domain-event emission.
 */
public final class User extends AggregateRoot<UserId> {

    private static final int MAX_REAL_NAME_LENGTH = 100;

    private UserId id;
    private TenantId tenantId;
    private Username username;
    private Email email;
    private PhoneNumber phoneNumber;
    private PasswordHash passwordHash;
    private String realName;
    private UserStatus status;
    private String externalId;
    private boolean externalUser;
    private boolean admin;
    private LocalDateTime createdTime;
    private LocalDateTime updatedTime;

    private User() {
    }

    /**
     * Complete persisted state used to reconstitute an aggregate without raising domain events.
     */
    public record UserSnapshot(
            UserId id,
            Username username,
            Email email,
            PhoneNumber phoneNumber,
            PasswordHash passwordHash,
            String realName,
            UserStatus status,
            TenantId tenantId,
            String externalId,
            boolean externalUser,
            boolean admin,
            Long version,
            LocalDateTime createdTime,
            LocalDateTime updatedTime
    ) {
        public UserSnapshot {
            Objects.requireNonNull(id, "id must not be null");
            Objects.requireNonNull(username, "username must not be null");
            Objects.requireNonNull(email, "email must not be null");
            Objects.requireNonNull(passwordHash, "passwordHash must not be null");
            Objects.requireNonNull(status, "status must not be null");
            Objects.requireNonNull(tenantId, "tenantId must not be null");
        }
    }

    public static User create(
            TenantId tenantId,
            Username username,
            Email email,
            PasswordHash passwordHash,
            String realName
    ) {
        return create(tenantId, username, email, null, passwordHash, realName);
    }

    public static User create(
            TenantId tenantId,
            Username username,
            Email email,
            PhoneNumber phoneNumber,
            PasswordHash passwordHash,
            String realName
    ) {
        if (tenantId == null) {
            throw new IllegalArgumentException("TenantId is required");
        }
        if (username == null) {
            throw new InvalidValueException("Username is required");
        }
        if (email == null) {
            throw new InvalidValueException("Email is required");
        }
        if (passwordHash == null) {
            throw new IllegalArgumentException("PasswordHash is required");
        }
        String normalizedRealName = normalizeRealName(realName);
        LocalDateTime now = nowUtc();

        User user = new User();
        user.tenantId = tenantId;
        user.username = username;
        user.email = email;
        user.phoneNumber = phoneNumber;
        user.passwordHash = passwordHash;
        user.realName = normalizedRealName;
        user.status = UserStatus.ACTIVE;
        user.externalUser = false;
        user.admin = false;
        user.createdTime = now;
        user.updatedTime = now;
        user.restoreVersion(0L);
        user.addDomainEvent(UserEvent.UserCreatedEvent.of(tenantId, username, email));
        return user;
    }

    public static User reconstitute(UserSnapshot snapshot) {
        Objects.requireNonNull(snapshot, "snapshot must not be null");
        User user = new User();
        user.id = snapshot.id();
        user.tenantId = snapshot.tenantId();
        user.username = snapshot.username();
        user.email = snapshot.email();
        user.phoneNumber = snapshot.phoneNumber();
        user.passwordHash = snapshot.passwordHash();
        user.realName = snapshot.realName();
        user.status = snapshot.status();
        user.externalId = snapshot.externalId();
        user.externalUser = snapshot.externalUser();
        user.admin = snapshot.admin();
        user.createdTime = snapshot.createdTime();
        user.updatedTime = snapshot.updatedTime();
        user.restoreVersion(snapshot.version());
        return user;
    }

    public void changeStatus(UserStatus targetStatus, String reason) {
        if (targetStatus == null) {
            throw new InvalidValueException("Target status must not be null");
        }
        if (targetStatus == UserStatus.DELETED) {
            throw new UserDomainException("Use delete() to soft-delete a user");
        }
        ensureNotDeleted();
        if (this.status == targetStatus) {
            return;
        }
        UserStatus previous = this.status;
        this.status = targetStatus;
        this.updatedTime = nowUtc();
        addDomainEvent(UserEvent.UserStatusChangedEvent.of(tenantId, id, previous, targetStatus, reason));
    }

    public void activate(String reason) {
        changeStatus(UserStatus.ACTIVE, reason);
    }

    public void deactivate(String reason) {
        changeStatus(UserStatus.INACTIVE, reason);
    }

    public void lock(String reason) {
        changeStatus(UserStatus.LOCKED, reason);
    }

    public void changeEmail(Email newEmail) {
        if (newEmail == null) {
            throw new InvalidValueException("Email must not be null");
        }
        ensureNotDeleted();
        if (this.email.equals(newEmail)) {
            return;
        }
        this.email = newEmail;
        this.updatedTime = nowUtc();
    }

    public void changePhoneNumber(PhoneNumber newPhoneNumber) {
        ensureNotDeleted();
        this.phoneNumber = newPhoneNumber;
        this.updatedTime = nowUtc();
    }

    public void promoteToAdmin() {
        ensureNotDeleted();
        this.admin = true;
        this.updatedTime = nowUtc();
    }

    public void revokeAdmin() {
        ensureNotDeleted();
        this.admin = false;
        this.updatedTime = nowUtc();
    }

    public void delete() {
        ensureNotDeleted();
        if (this.admin) {
            throw new UserDomainException("Administrator user cannot be deleted");
        }
        UserStatus previous = this.status;
        this.status = UserStatus.DELETED;
        this.updatedTime = nowUtc();
        addDomainEvent(UserEvent.UserStatusChangedEvent.of(tenantId, id, previous, UserStatus.DELETED, "deleted"));
    }

    /**
     * Synchronizes database-assigned identity, optimistic-lock version, and timestamps on the
     * same aggregate instance so pending domain events remain intact for post-commit dispatch.
     */
    public void onPersisted(
            UserId persistedId,
            Long persistedVersion,
            LocalDateTime persistedCreatedTime,
            LocalDateTime persistedUpdatedTime
    ) {
        this.id = Objects.requireNonNull(persistedId, "persistedId must not be null");
        restoreVersion(Objects.requireNonNull(persistedVersion, "persistedVersion must not be null"));
        if (persistedCreatedTime != null) {
            this.createdTime = persistedCreatedTime;
        }
        if (persistedUpdatedTime != null) {
            this.updatedTime = persistedUpdatedTime;
        }
    }

    public boolean isDeleted() {
        return this.status == UserStatus.DELETED;
    }

    public boolean isActive() {
        return this.status == UserStatus.ACTIVE;
    }

    @Override
    public UserId getId() {
        return id;
    }

    public TenantId getTenantId() {
        return tenantId;
    }

    public Username getUsername() {
        return username;
    }

    public Email getEmail() {
        return email;
    }

    public PhoneNumber getPhoneNumber() {
        return phoneNumber;
    }

    public PasswordHash getPasswordHash() {
        return passwordHash;
    }

    public String getRealName() {
        return realName;
    }

    public UserStatus getStatus() {
        return status;
    }

    public String getExternalId() {
        return externalId;
    }

    public boolean isExternalUser() {
        return externalUser;
    }

    public boolean isAdmin() {
        return admin;
    }

    public LocalDateTime getCreatedTime() {
        return createdTime;
    }

    public LocalDateTime getUpdatedTime() {
        return updatedTime;
    }

    private void ensureNotDeleted() {
        if (isDeleted()) {
            throw new UserDomainException("Deleted user cannot be modified");
        }
    }

    private static String normalizeRealName(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > MAX_REAL_NAME_LENGTH) {
            throw new InvalidValueException("Real name must not exceed 100 characters");
        }
        return trimmed;
    }

    private static LocalDateTime nowUtc() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof User that)) {
            return false;
        }
        return id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
