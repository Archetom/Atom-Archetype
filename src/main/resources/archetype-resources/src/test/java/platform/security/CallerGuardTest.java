package ${package}.platform.security;

import ${package}.platform.contract.ErrorCode;
import ${package}.platform.contract.NonRetryableAppException;
import ${package}.platform.domain.TenantId;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CallerGuardTest {

    private final CallerGuard guard = new CallerGuard();

    @Test
    void rejectsNullCallerWithAuthenticationRequired() {
        NonRetryableAppException ex = assertThrows(
                NonRetryableAppException.class,
                () -> guard.requireTenant(null, "users:read"));
        assertEquals(ErrorCode.AUTHENTICATION_REQUIRED, ex.errorCode());
    }

    @Test
    void rejectsCallerWithoutRequiredAuthority() {
        AuthenticatedCaller caller = new AuthenticatedCaller(10L, 20L, Set.of("users:read"));
        NonRetryableAppException ex = assertThrows(
                NonRetryableAppException.class,
                () -> guard.requireTenant(caller, "users:write"));
        assertEquals(ErrorCode.ACCESS_DENIED, ex.errorCode());
    }

    @Test
    void returnsVerifiedTenantIdWhenAuthorized() {
        AuthenticatedCaller caller = new AuthenticatedCaller(10L, 42L, Set.of("users:write"));
        TenantId tenantId = guard.requireTenant(caller, "users:write");
        assertEquals(42L, tenantId.value());
    }
}
