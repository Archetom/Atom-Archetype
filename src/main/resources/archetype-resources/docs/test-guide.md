# Testing guide

Test domain invariants in pure Java, application orchestration against ports, static boundaries via ArchUnit, and persistence/HTTP security end to end with MySQL Testcontainers.

## Commands

```bash
make agent-check SCOPE=fast      # Unit tests + ArchitectureBoundaryTest (no Docker)
make agent-check                 # Default full gate: fast + MySQL Testcontainers (requires Docker)
make agent-check SCOPE=docs      # Git whitespace check (requires independent Git root)
make agent-check SCOPE=affected  # Conservative Git-based scope selector
```

Direct Maven commands:

```bash
CI=false sh ./mvnw test          # Unit + ArchUnit tests
CI=true sh ./mvnw test           # Includes @EnabledIfEnvironmentVariable(named = "CI", matches = "true")
```

`SCOPE=affected` narrows only prose edits (`docs`) or isolated non-sensitive unit-test edits within a single feature's `domain` or `app` test slice (`fast`); production code, adapters, migrations, POMs, and sensitive keywords select `full`. Missing Docker causes `full` to exit nonzero with `"status":"blocked"`.

## Test layers

| Layer | Location | Purpose |
| --- | --- | --- |
| Architecture | `ArchitectureBoundaryTest`, `ArchitectureBoundaryRulesTest` | Enforces domain purity, inward dependencies, cross-feature encapsulation, package-private adapters, mandatory `TenantId` repository signatures, and zero Lombok/MapStruct/`ThreadLocal` |
| Domain | `features.<name>.domain.*Test` | Pure JUnit tests for aggregate factories, `reconstitute` without events, state transitions, and value-object validation |
| Application & Platform | `features.<name>.app.*Test`, `platform.**.*Test` | Authority checks, `CommandTemplate` pre-tx `prepare` & rollback, `QueryTemplate` cache short-circuit, `AfterCommitExecutor` callback isolation, JWT/dev-header auth, and `RestExceptionAdvice` status mapping |
| Integration | `BaseIntegrationTest`, `*IntegrationTest` | Real MySQL Testcontainer (pinned to `docker-compose.yml`), Flyway migrations, tenant SQL isolation, optimistic locking, unique-key translation, bearer JWT & route security, and OpenAPI schema checks |

## Persistence

Every persistence or Flyway migration test should run against MySQL Testcontainers (`BaseIntegrationTest`) without wrapping the test method in a rollback-only `@Transactional`, so real commits, `version` optimistic-lock conflicts, unique constraints, and `AfterCommitExecutor` callbacks are exercised realistically:

- Verify empty-database Flyway execution and, when adding columns to existing tables, pre-populated row upgrades.
- Verify round-trip aggregate `save` and `findById` reconstruction (`version` preserved, zero spurious domain events).
- Verify tenant isolation (`tenantA` data is invisible and unmodifiable under `tenantB`).
- Verify concurrent stale `save` throws `AggregateVersionConflictException` (mapped to HTTP 409).

## Authentication in tests

- **Guarded dev headers**: `src/test/resources/application-test.yml` enables `X-Dev-User-Id` and `X-Dev-Tenant-Id` on the test classpath only (`BaseIntegrationTest.withTestActor`).
- **Signed bearer JWTs**: `@Import(TestTokens.TrustedIssuer.class)` registers an ephemeral RSA `JwtDecoder`; `TestTokens.token(actorId, tenantId, scopes)` signs tokens to verify 401/403/cross-tenant behavior identically to production.
