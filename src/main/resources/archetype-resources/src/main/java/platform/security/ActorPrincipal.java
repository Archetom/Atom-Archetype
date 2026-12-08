package ${package}.platform.security;

/**
 * Verified principal stored in Spring Security's authentication context by JWT or dev-header adapters.
 */
public record ActorPrincipal(long userId, long tenantId) {

    public ActorPrincipal {
        if (userId <= 0) {
            throw new IllegalArgumentException("userId must be positive");
        }
        if (tenantId <= 0) {
            throw new IllegalArgumentException("tenantId must be positive");
        }
    }
}
