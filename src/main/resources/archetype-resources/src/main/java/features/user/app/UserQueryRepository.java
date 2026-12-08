package ${package}.features.user.app;

import ${package}.features.user.domain.UserId;
import ${package}.features.user.domain.UserStatus;
import ${package}.platform.contract.PageResult;
import ${package}.platform.domain.TenantId;

import java.util.Optional;

/**
 * Lightweight CQRS read port projecting visible (non-deleted) users directly to {@link UserView}
 * records without reconstructing full domain aggregates.
 */
public interface UserQueryRepository {

    Optional<UserView> findVisibleById(TenantId tenantId, UserId userId);

    PageResult<UserView> queryVisibleUsers(
            TenantId tenantId,
            String username,
            String email,
            UserStatus status,
            int page,
            int size);
}
