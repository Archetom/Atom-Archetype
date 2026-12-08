package com.example.benchmark;

import com.example.benchmark.features.user.domain.Email;
import com.example.benchmark.features.user.domain.PasswordHash;
import com.example.benchmark.features.user.domain.User;
import com.example.benchmark.features.user.domain.UserDomainException;
import com.example.benchmark.features.user.domain.UserEvent;
import com.example.benchmark.features.user.domain.UserId;
import com.example.benchmark.features.user.domain.UserStatus;
import com.example.benchmark.features.user.domain.Username;
import com.example.benchmark.platform.domain.TenantId;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BenchmarkDomainInvariantTest {
    @Test
    void lockedUserCannotDirectlyBecomeActive() {
        User user = persisted();
        user.lock("review");
        user.clearDomainEvents();
        var updated = user.getUpdatedTime();
        assertThrows(UserDomainException.class, () -> user.changeStatus(UserStatus.ACTIVE, "skip review"));
        assertEquals(UserStatus.LOCKED, user.getStatus());
        assertEquals(updated, user.getUpdatedTime());
        assertTrue(user.getDomainEvents().isEmpty());
    }

    @Test
    void inactiveReviewAllowsActivationAndPreservesEvents() {
        User user = persisted();
        user.lock("review");
        user.clearDomainEvents();
        user.changeStatus(UserStatus.INACTIVE, "review complete");
        user.changeStatus(UserStatus.ACTIVE, "activate");
        assertEquals(UserStatus.ACTIVE, user.getStatus());
        assertEquals(2, user.getDomainEvents().size());
        UserEvent.UserStatusChangedEvent reviewed =
                (UserEvent.UserStatusChangedEvent) user.getDomainEvents().getFirst();
        UserEvent.UserStatusChangedEvent activated =
                (UserEvent.UserStatusChangedEvent) user.getDomainEvents().getLast();
        assertEquals(UserStatus.LOCKED, reviewed.previousStatus());
        assertEquals(UserStatus.INACTIVE, reviewed.currentStatus());
        assertEquals(UserStatus.INACTIVE, activated.previousStatus());
        assertEquals(UserStatus.ACTIVE, activated.currentStatus());
    }

    @Test
    void reconstitutedLockedUserMustFollowTheSameRule() {
        User original = persisted();
        User user = User.reconstitute(new User.UserSnapshot(original.getId(), original.getUsername(),
                original.getEmail(), original.getPhoneNumber(), original.getPasswordHash(), original.getRealName(),
                UserStatus.LOCKED, original.getTenantId(), null, false, false, 4L,
                original.getCreatedTime(), original.getUpdatedTime()));
        assertEquals(4L, user.getVersion());
        assertTrue(user.getDomainEvents().isEmpty());
        assertThrows(UserDomainException.class, () -> user.changeStatus(UserStatus.ACTIVE, "skip review"));
        assertEquals(UserStatus.LOCKED, user.getStatus());
    }

    @Test
    void sameStatusRemainsANoOp() {
        User user = persisted();
        user.lock("review");
        user.clearDomainEvents();
        var updated = user.getUpdatedTime();
        assertDoesNotThrow(() -> user.changeStatus(UserStatus.LOCKED, "already locked"));
        assertEquals(updated, user.getUpdatedTime());
        assertTrue(user.getDomainEvents().isEmpty());
    }

    @Test
    void deletionAndExistingTransitionsRemainProtected() {
        User user = persisted();
        user.changeStatus(UserStatus.INACTIVE, "deactivate");
        user.changeStatus(UserStatus.ACTIVE, "activate");
        assertThrows(UserDomainException.class, () -> user.changeStatus(UserStatus.DELETED, "bypass delete"));
        user.delete();
        assertThrows(UserDomainException.class, () -> user.changeStatus(UserStatus.INACTIVE, "revive"));
        assertEquals(UserStatus.DELETED, user.getStatus());
    }

    private User persisted() {
        User user = User.create(new TenantId(11L), new Username("owner"),
                new Email("owner@example.com"), PasswordHash.fromTrustedHash("trusted-benchmark-hash"), "Owner");
        user.onPersisted(new UserId(1L), 0L, user.getCreatedTime(), user.getUpdatedTime());
        user.clearDomainEvents();
        return user;
    }
}
