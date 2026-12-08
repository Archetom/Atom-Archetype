# Architecture

This application uses an **Agent-Native Domain-Driven Design** architecture inside a single Maven module. Physical multi-module ceremony and black-box annotation processors (Lombok, MapStruct) are replaced by high-locality vertical feature slices (`features.<name>`) and fast, self-healing ArchUnit bytecode guardrails (`ArchitectureBoundaryTest`).

## Package topology and dependency direction

Dependencies always point inward:

```text
features.<name>.adapter  ──►  features.<name>.app  ──►  features.<name>.domain
       │                              │                         │
       ▼                              ▼                         ▼
 platform.{web,persistence}   platform.{usecase,        platform.domain
                               security,cache,contract}
```

| Package | Owns | Excludes |
| --- | --- | --- |
| `platform.domain` | `AggregateRoot`, `DomainEvent`, `DomainEventPublisher`, `DomainError`, `DomainException`, `InvalidValueException`, `TenantId`, `PasswordHasher` | Spring, SQL, HTTP, Jackson, Bean Validation |
| `platform.contract` | Self-contained boundary records (`PageResult<T>`, `ApiError`, `ErrorCode`, `AppException`, `OperationCode`) | Spring, SQL, HTTP, feature types |
| `platform.security` | `AuthenticatedCaller`, `CallerGuard`, `@CurrentCaller`, `ActorPrincipal`, bearer JWT mapping, `TrustedHeaderAuthenticationFilter`, `ApiRouteAuthorization` | Feature business rules |
| `platform.usecase` | Functional `CommandTemplate`, `QueryTemplate`, `AfterCommitExecutor`, `DomainEventDispatcher`, `AsyncTaskConfig` | SQL or HTTP transport code |
| `platform.persistence` | Fail-closed `TenantJdbcSupport` wrapping Spring `JdbcClient` with mandatory `TenantId` binding and optimistic-lock assertions | Domain policy |
| `platform.cache` | Tenant-prefixed `CacheStore`, `NoOpCacheStore`, `RedisCacheStore` | Authoritative state |
| `platform.web` | `SecurityConfig`, `RestExceptionAdvice`, `RequestIdFilter`, `CurrentCallerArgumentResolver`, `OpenApiConfig` | Business invariants |
| `features.<name>.domain` | Aggregates, `Snapshot` records, value-object records, `sealed` domain events, domain errors, `*Repository` ports | Any framework, SQL, HTTP, or `app`/`adapter` import |
| `features.<name>.app` | Command/query/view records, authority constants, `OperationCode` enums, lightweight `*QueryRepository` ports, `@Service *UseCases` | `adapter`, `platform.persistence`, `platform.web`, raw JDBC/MVC |
| `features.<name>.adapter` | **Package-private** `*Controller`, `*RouteAuthorization`, `Jdbc*Repository`, external adapters | Cross-feature public exposure |

## Request, command, and query flow

```text
HTTP Request (Bearer JWT or guarded X-Dev-* headers)
  -> Spring Security establishes ActorPrincipal + authorities
  -> Controller (@CurrentCaller AuthenticatedCaller) delegates to *UseCases
  -> CommandTemplate / QueryTemplate verifies authority via CallerGuard -> TenantId
  -> Write path: Aggregate enforces invariants -> UserRepository.save (version check) -> AfterCommitExecutor
  -> Read path: CacheStore short-circuit (no DB connection) OR UserQueryRepository SQL -> View record
  -> Controller returns typed View record; RestExceptionAdvice maps failures to ApiError JSON
```

`AuthenticatedCaller` is server-established context and never appears in request records or query strings. Unauthenticated calls reach `CallerGuard` as `null` and fail closed with `AUTHENTICATION_REQUIRED` (HTTP 401).

## Transactions, lightweight CQRS, and side effects

- **Commands (`CommandTemplate`)**: Runs optional `prepare(tenantId)` **outside** any transaction (so CPU-heavy work such as BCrypt password hashing never holds a database connection), then executes domain mutation and persistence inside an independent `PROPAGATION_REQUIRES_NEW` write transaction. Any `DomainException`, `AppException`, or unexpected `RuntimeException` rolls back the transaction deterministically before `RestExceptionAdvice` maps the error.
- **Queries (`QueryTemplate`)**: Runs `CallerGuard` first, optionally serves cache hits via `executeWithCache` without opening a transaction or borrowing a connection, and executes database reads inside a read-only `REPEATABLE_READ` snapshot. Read-only views and paginated lists project directly from SQL to immutable `record` views (`UserQueryRepository`) without forcing aggregate reconstruction.
- **Post-commit side effects (`AfterCommitExecutor`)**: Domain event dispatch and cache writes/evictions are registered as separate callbacks so rollback exposes neither and one callback failure cannot suppress the other. Cross-service delivery durability requires a transactional outbox written in the same database transaction.

## Persistence, tenancy, and schema

- Every method on a feature `*Repository` / `*QueryRepository` port and `@Repository` adapter **must accept `TenantId`** (enforced at bytecode level by `ArchitectureBoundaryTest`).
- Feature repositories inject `TenantJdbcSupport` (never raw `JdbcClient`, `JdbcTemplate`, or `DataSource`). `TenantJdbcSupport.sql(tenantId, sql)` rejects null tenants and binds `:tenantId` automatically.
- Aggregate updates execute `TenantJdbcSupport.updateWithOptimisticLock(...)` (`WHERE id = :id AND tenant_id = :tenantId AND version = :expectedVersion`), throwing `AggregateVersionConflictException` (HTTP 409) when zero rows match.
- Flyway (`src/main/resources/db/migration/V<N>__*.sql`) is the sole schema source.
- Redis is disabled by default (`NoOpCacheStore`); enabling Redis never alters authorization or correctness.

See [configuration](configuration.md), [object layering](object-layering.md), and [development workflow](usage-guide.md) for implementation details.
