package ${package}.features.user.domain;

import ${package}.platform.domain.TenantId;

import java.util.Optional;

/**
 * Tenant-scoped persistence port for the {@link User} aggregate.
 *
 * <p>Every method requires an explicit {@link TenantId}; unscoped access is prohibited by
 * {@code ArchitectureBoundaryTest}.</p>
 */
public interface UserRepository {

    User save(TenantId tenantId, User user);

    Optional<User> findById(TenantId tenantId, UserId userId);

    boolean existsByUsername(TenantId tenantId, String username);

    boolean existsByEmail(TenantId tenantId, String email);
}
