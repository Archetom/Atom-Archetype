package ${package}.platform.security;

import java.util.Objects;
import java.util.Set;

/**
 * Verified server-side caller identity, tenant, and granted authorities.
 *
 * <p>Never deserialized from HTTP request bodies or query parameters.</p>
 */
public record AuthenticatedCaller(long actorId, long tenantId, Set<String> authorities) {

    public AuthenticatedCaller {
        if (actorId <= 0) {
            throw new IllegalArgumentException("actorId must be positive");
        }
        if (tenantId <= 0) {
            throw new IllegalArgumentException("tenantId must be positive");
        }
        authorities = authorities == null
                ? Set.of()
                : Set.copyOf(Objects.requireNonNull(authorities));
    }

    public boolean hasAuthority(String authority) {
        return authority != null && !authority.isBlank() && authorities.contains(authority);
    }
}
