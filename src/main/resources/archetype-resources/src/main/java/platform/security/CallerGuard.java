package ${package}.platform.security;

import ${package}.platform.contract.ErrorCode;
import ${package}.platform.contract.NonRetryableAppException;
import ${package}.platform.domain.TenantId;
import org.springframework.stereotype.Component;

/**
 * Central guard that verifies caller authentication, checks required authority,
 * and extracts the verified {@link TenantId}.
 */
@Component
public class CallerGuard {

    public TenantId requireTenant(AuthenticatedCaller caller, String authority) {
        if (caller == null) {
            throw new NonRetryableAppException(
                    ErrorCode.AUTHENTICATION_REQUIRED,
                    "Authenticated caller is required");
        }
        if (authority == null || authority.isBlank() || !caller.hasAuthority(authority)) {
            throw new NonRetryableAppException(
                    ErrorCode.ACCESS_DENIED,
                    "Caller does not have the required authority");
        }
        return new TenantId(caller.tenantId());
    }
}
