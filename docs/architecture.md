# Architecture

Atom Archetype 3.0 generates a single-module Maven application designed specifically for AI Coding Agents: **high context locality through vertical feature slices**, **zero black-box annotation processors**, **explicit SQL via Spring `JdbcClient`**, and **self-healing ArchUnit bytecode guardrails**.

## Package topology and inward dependencies

```text
HTTP Request (Bearer JWT / guarded X-Dev-* headers)
  │
  ▼
features.<name>.adapter (package-private)
  ├─ *Controller (@CurrentCaller) ──────────┐
  └─ *RouteAuthorization                    ▼
                                  features.<name>.app
                                    ├─ *UseCases (CommandTemplate / QueryTemplate)
                                    ├─ *QueryRepository (lightweight CQRS read port) ◄──┐
                                    └─ Command / Query / View records                   │
                                            │                                           │
                                            ▼                                           │
                                  features.<name>.domain (pure Java 27)                 │
                                    ├─ AggregateRoot + Snapshot + ValueObject records   │
                                    ├─ sealed DomainEvent records                       │
                                    └─ *Repository (aggregate write/load port) ◄────────┤
                                                                                        │
                                            Jdbc*Repository (package-private) ──────────┘
                                                      │
                                                      ▼
                                      platform.persistence.TenantJdbcSupport
                                        (mandatory TenantId + version lock)
```

| Package | Owns | Excludes |
|---|---|---|
| `platform.domain` | `AggregateRoot`, `DomainEvent`, `DomainError`, `DomainException`, `InvalidValueException`, `TenantId`, `PasswordHasher` | Spring, JDBC, HTTP, Jackson, Bean Validation |
| `platform.contract` | Self-contained `PageResult<T>`, `ApiError`, `ErrorCode`, `AppException`, `OperationCode` | Spring, JDBC, HTTP, feature types |
| `platform.security` | `AuthenticatedCaller`, `CallerGuard`, `@CurrentCaller`, `ActorPrincipal`, JWT claim converter, `TrustedHeaderAuthenticationFilter`, `ApiRouteAuthorization` | Feature rules |
| `platform.usecase` | Functional `CommandTemplate`, `QueryTemplate`, `AfterCommitExecutor`, `DomainEventDispatcher`, `AsyncTaskConfig` | SQL and servlet adapters |
| `platform.persistence` | `TenantJdbcSupport` wrapping Spring `JdbcClient` with mandatory `:tenantId` binding and optimistic-lock checks | Public HTTP contracts |
| `platform.cache` | Tenant-prefixed `CacheStore`, `NoOpCacheStore`, `RedisCacheStore` | Authoritative persistence |
| `platform.web` | `SecurityConfig`, `RestExceptionAdvice`, `RequestIdFilter`, `CurrentCallerArgumentResolver`, `OpenApiConfig` | Domain invariants |
| `features.<name>.domain` | Pure Java 27 aggregates, `Snapshot` records, value-object records, `sealed` events, `*Repository` ports | Spring, SQL, HTTP, validation, `app`, `adapter` |
| `features.<name>.app` | `*UseCases`, command/query/view records, `*Authorities`, `*Operation`, `*QueryRepository` ports | `adapter`, `platform.persistence`, `platform.web` |
| `features.<name>.adapter` | **Package-private** `*Controller`, `*RouteAuthorization`, `Jdbc*Repository`, external adapters | Cross-feature public coupling |

## Why single-module + vertical slices for Agents?

1. **Context locality**: An entire feature (`domain` + `app` + `adapter`) lives under `features/<name>/` (~12 concise files instead of ~38 scattered across 11 Maven modules).
2. **Zero compile-time black boxes**: Replacing Lombok, MapStruct, MyBatis XML, and external `atom-common` binaries with native Java 27 `record` and `sealed` types makes 100% of contracts readable in-repo with exact compiler line numbers.
3. **Self-healing bytecode enforcement**: `ArchitectureBoundaryTest` runs in < 1 second, checks package dependencies, aggregate immutability, package-private adapter encapsulation, cross-feature isolation, and **mandatory `TenantId` parameters on every repository method**, outputting explicit `Fix:` instructions whenever a rule is broken.

## Functional use-case templates and lightweight CQRS

- **Write path (`CommandTemplate`)**: Verifies authority via `CallerGuard`, executes optional CPU-heavy `prepare(tenantId)` **before** opening a DB transaction, and runs aggregate mutation + `TenantJdbcSupport` persistence inside an independent `REQUIRES_NEW` write transaction. Failures roll back deterministically and propagate structured `OperationCode` metadata to `RestExceptionAdvice`.
- **Read path (`QueryTemplate`)**: Verifies authority, optionally short-circuits cache hits via `executeWithCache` without borrowing a DB connection, and runs `UserQueryRepository` SQL projections inside a read-only `REPEATABLE_READ` transaction directly into tenant-safe `*View` records.
- **Post-commit isolation (`AfterCommitExecutor`)**: Domain event dispatch and cache updates register as separate post-commit callbacks. Guaranteed cross-service delivery requires a transactional outbox.
