# Example contract: tenant-owned users

This reference illustrates the [domain contract format](../domain/README.md) using the removable `features.user` vertical slice. It lives under `docs/examples/` because it is not a binding product requirement for your application after `make clean-sample`.

## Terms and boundary

- **User (`features.user.domain.User`)**: Tenant-owned aggregate root tracking identity, contact attributes, password hash, admin deletion-protection flag, optimistic-lock `version`, and lifecycle `UserStatus`.
- **Tenant (`platform.domain.TenantId`)**: Explicit ownership scope derived solely from `AuthenticatedCaller` via `CallerGuard`.
- **Soft deletion**: Represented exclusively by `UserStatus.DELETED` (no `deleted_time` column).

## Executable invariants in the sample

| ID | Invariant | Regression test landmark |
| --- | --- | --- |
| USER-01 | New users belong to a verified tenant, start `ACTIVE` at `version = 0`, and collect `UserCreatedEvent`. | `UserTest.createInitializesActiveUserAndEmitsCreatedEvent` |
| USER-02 | `reconstitute(UserSnapshot)` restores persisted `version` without raising domain events. | `UserTest.reconstituteRestoresVersionWithoutRaisingDomainEvents` |
| USER-03 | Only `delete()` enters `DELETED`; administrator records cannot be deleted; deleted users cannot transition. | `UserTest.enforcesLifecycleTransitionsAndAdminDeleteProtection` |
| USER-04 | Queries and writes are isolated per `TenantId`; cross-tenant reads return 404. | `UserIntegrationTest.fullHttpLifecycleIsolatesTenantsAndMasksPhoneNumbers` |
| USER-05 | Concurrent stale aggregate writes fail with `AggregateVersionConflictException`. | `UserIntegrationTest.repositoryEnforcesTenantIsolationUniqueTranslationAndOptimisticLocking` |

## Events and post-commit semantics

`UserEvent.UserCreatedEvent` and `UserEvent.UserStatusChangedEvent` are collected in-memory on the aggregate and dispatched via `AfterCommitExecutor` independently of `CacheStore` updates. Rollback suppresses both. Cross-service delivery guarantees require a transactional outbox.
