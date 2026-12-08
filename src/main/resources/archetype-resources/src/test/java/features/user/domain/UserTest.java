package ${package}.features.user.domain;

import ${package}.platform.domain.DomainEvent;
import ${package}.platform.domain.InvalidValueException;
import ${package}.platform.domain.TenantId;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserTest {

    @Test
    void createInitializesActiveUserAndEmitsCreatedEvent() {
        User user = User.create(
                new TenantId(1L),
                new Username("alice_01"),
                new Email("Alice@Example.com"),
                new PhoneNumber("+8613800138000"),
                PasswordHash.fromTrustedHash("hashed"),
                "Alice");

        assertEquals(UserStatus.ACTIVE, user.getStatus());
        assertEquals("alice@example.com", user.getEmail().value());
        assertEquals("+861******8000", user.getPhoneNumber().masked());
        assertEquals("+861******8000", user.getPhoneNumber().toString());
        assertEquals(0L, user.getVersion());

        List<DomainEvent> events = user.pullDomainEvents();
        assertEquals(1, events.size());
        assertInstanceOf(UserEvent.UserCreatedEvent.class, events.getFirst());
        assertFalse(user.hasDomainEvents());
    }

    @Test
    void reconstituteRestoresVersionWithoutRaisingDomainEvents() {
        LocalDateTime now = LocalDateTime.of(2026, 10, 1, 12, 0);
        User restored = User.reconstitute(new User.UserSnapshot(
                new UserId(42L),
                new Username("bob"),
                new Email("bob@example.com"),
                null,
                PasswordHash.fromTrustedHash("hashed"),
                "Bob",
                UserStatus.LOCKED,
                new TenantId(7L),
                "ext-1",
                true,
                false,
                5L,
                now,
                now));

        assertEquals(42L, restored.getId().value());
        assertEquals(5L, restored.getVersion());
        assertEquals(UserStatus.LOCKED, restored.getStatus());
        assertFalse(restored.hasDomainEvents());
    }

    @Test
    void enforcesLifecycleTransitionsAndAdminDeleteProtection() {
        User user = User.create(
                new TenantId(1L),
                new Username("charlie"),
                new Email("charlie@example.com"),
                PasswordHash.fromTrustedHash("hashed"),
                "Charlie");
        user.clearDomainEvents();

        // Direct transition to DELETED via changeStatus is prohibited.
        assertThrows(UserDomainException.class, () -> user.changeStatus(UserStatus.DELETED, "bypass"));

        user.lock("suspicious login");
        assertEquals(UserStatus.LOCKED, user.getStatus());
        assertEquals(1, user.pullDomainEvents().size());

        user.promoteToAdmin();
        assertThrows(UserDomainException.class, user::delete);

        user.revokeAdmin();
        user.delete();
        assertTrue(user.isDeleted());
        assertThrows(UserDomainException.class, () -> user.activate("revive"));
    }

    @Test
    void valueObjectsAndPasswordPolicyRejectMalformedCallerInput() {
        assertThrows(InvalidValueException.class, () -> new Username("ab"));
        assertThrows(InvalidValueException.class, () -> new Email("not-an-email"));
        assertThrows(InvalidValueException.class, () -> new PhoneNumber("13800138000"));
        assertThrows(InvalidValueException.class, () -> PasswordPolicy.validate("short1"));
        assertThrows(InvalidValueException.class, () -> PasswordPolicy.validate("onlyletters123".replaceAll("\\d", "")));
    }
}
