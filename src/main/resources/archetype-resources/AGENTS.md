# AGENTS.md

This guide defines the mandatory contracts of this Agent-Native Java 27 + Spring Boot 4.2 DDD application. Inside the archetype repository, edit template files and run the archetype root's verification commands; run commands below from a generated project root.

## Working agreement

- Complete authorized work and required checks; preserve unrelated changes. Resolve routine choices from existing code; ask when missing business context alters behavior or authorization.
- Inspect nearby vertical-slice code and tests first; use [llms.txt](llms.txt) to locate deeper docs.
- Load only the relevant Skill: [create-feature](.agents/skills/create-feature/SKILL.md), [add-api](.agents/skills/add-api/SKILL.md), [add-migration](.agents/skills/add-migration/SKILL.md), [review-architecture](.agents/skills/review-architecture/SKILL.md), or [verify-change](.agents/skills/verify-change/SKILL.md).
- Update affected regression tests and documentation with behavior changes. Report changes, check outcomes, and any blocked coverage concisely.
- The [domain contract guide](docs/domain/README.md) is an optional business documentation format; [docs/examples/domain-contract.md](docs/examples/domain-contract.md) is illustrative only, not a product requirement.

## Architecture and package topology

- **Single Maven module, vertical feature slices**:
  - `platform.*` owns reusable, feature-agnostic building blocks (`domain`, `contract`, `security`, `usecase`, `persistence`, `cache`, `web`).
  - `features.<feature>.*` owns each business bounded context / aggregate slice, split inward into `domain`, `app`, and `adapter`.
- **Dependency rules (enforced with `Fix:` hints by `ArchitectureBoundaryTest`)**:
  - `platform.domain` and `features.<feature>.domain` are pure Java 27: zero Spring, JDBC, SQL, Servlet, Jackson, Bean Validation, `app`, or `adapter` imports.
  - `platform.contract` is framework-neutral (`PageResult`, `ApiError`, `ErrorCode`, `AppException`).
  - `features.<feature>.app` orchestrates use cases and ports; it never imports `adapter`, `platform.persistence`, `platform.web`, or `org.springframework.jdbc`/`web`.
  - `features.<feature>.adapter` classes (`*Controller`, `Jdbc*Repository`, `*RouteAuthorization`, external adapters) must be **package-private** (no `public` modifier). Controllers delegate to `app` use cases and never touch `domain` entities/repositories or persistence directly.
  - Feature `A` never imports `features.B.adapter.*` or `features.B.domain.*Repository`; collaborate across features only through `features.B.app` contracts or domain events.
- **Zero black-box codegen**: Do not introduce Lombok, MapStruct, or `ThreadLocal`. Use Java 27 `record` types, `sealed` hierarchies, explicit static mapping methods (e.g. `UserView.from(user)`), and `LoggerFactory.getLogger(...)`.

## Security and multi-tenancy

- Controllers resolve verified callers exclusively via `@CurrentCaller AuthenticatedCaller caller` (backed by `AuthenticatedCallerResolver`), never from request bodies, path/query parameters, or unverified headers.
- Use cases validate authority and extract `TenantId` through `CallerGuard` (automatically invoked by `CommandTemplate` and `QueryTemplate`).
- Declare HTTP route authorities in one package-private `ApiRouteAuthorization` bean per feature using the same constants checked in the use case (e.g. `UserAuthorities`).
- Every feature `*Repository` port method and `@Repository` adapter method **must accept `TenantId` explicitly** (enforced at bytecode level by `ArchitectureBoundaryTest`). Feature repositories inject `TenantJdbcSupport` (never raw `JdbcClient`, `JdbcTemplate`, or `DataSource`) and filter SQL by `tenant_id = :tenantId`. `CacheStore` also requires `TenantId` on every call.
- Production authenticates bearer JWTs (`ActorJwtAuthenticationConverter` -> `ActorPrincipal`). Guarded `X-Dev-User-Id`/`X-Dev-Tenant-Id` headers exist only under `(dev | test) & !prod` when explicitly enabled and never grant client-supplied authorities.
- Never log or echo passwords, tokens, secrets, raw request bodies, or internal exception messages. `RestExceptionAdvice` maps `DomainException` and `AppException` to stable `ApiError` HTTP responses.

## Domain, persistence, and transactions

- **Write path (Strict DDD)**: Aggregates extend `AggregateRoot`, forbid public `set*` mutators, create new state via named factories, restore persisted rows via `reconstitute(*Snapshot)` without raising events, and synchronize post-write ID/version via `onPersisted(...)` on the same instance. Updates check and increment `version` through `TenantJdbcSupport.updateWithOptimisticLock(...)`, throwing `AggregateVersionConflictException` when zero rows match.
- **Read path (Lightweight CQRS)**: Read-only detail/list queries may project directly from SQL into tenant-safe `record` views (omitting `tenantId` and `passwordHash`, masking PII) through a `*QueryRepository` port taking `TenantId`.
- In the removable `features.user` sample, `UserStatus.DELETED` is the only soft-delete representation; do not add `deleted_time`.
- Flyway (`src/main/resources/db/migration/V<N>__*.sql`) is the sole schema source. Never edit applied migrations. Redis is optional (`atom.redis.enabled=false` uses `NoOpCacheStore`).
- State changes use `CommandTemplate` (`prepare` runs outside any transaction; `inTransaction` runs in an independent `REQUIRES_NEW` write transaction). Reads use `QueryTemplate` (`executeWithCache` serves cache hits before opening a transaction; DB reads use a read-only `REPEATABLE_READ` transaction).
- Register post-commit domain events and cache mutations separately via `AfterCommitExecutor`. Cross-service delivery guarantees require a transactional outbox.
- Value objects reject caller input with `InvalidValueException` (HTTP 400); internal programming/invariant bugs use `IllegalArgumentException` or `IllegalStateException` (HTTP 500).

## Verification

Run from the generated project root with Java 27:

```bash
# Default full gate: unit + ArchUnit + MySQL Testcontainers integration suite.
make agent-check

# Fast non-Docker gate: unit tests + ArchitectureBoundaryTest.
make agent-check SCOPE=fast

# Conservative Git-based selector (narrows only isolated single-slice domain/app unit-test edits).
make agent-check SCOPE=affected

# Direct Maven commands:
CI=false sh ./mvnw test
CI=true sh ./mvnw test
```

- Prose-only edits: verify links, facts, and `git diff --check`.
- Static/domain/application unit changes: run `CI=false sh ./mvnw test` (includes `ArchitectureBoundaryTest`).
- Persistence, Flyway, security, authentication, transaction, cache, or event changes: require `CI=true sh ./mvnw test` with Docker running. Report blocked checks explicitly if Docker is unavailable.
- Sample cleanup changes: test on a disposable copy with `make clean-sample` twice, `bash scripts/check-clean-sample.sh`, and `CI=true sh ./mvnw clean test`.
