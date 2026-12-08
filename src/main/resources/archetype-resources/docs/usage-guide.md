# Development workflow

Follow this workflow when adding or evolving features in a generated project. Mandatory boundaries live in [AGENTS.md](../AGENTS.md) and [architecture](architecture.md).

## Local development loop

```bash
docker compose up -d mysql

ATOM_SECURITY_TRUSTED_HEADER_ENABLED=true \
  sh ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

Call an endpoint using guarded development headers:

```bash
curl \
  -H 'X-Dev-User-Id: 1' \
  -H 'X-Dev-Tenant-Id: 1' \
  http://localhost:8080/api/v1/users
```

## Add a vertical feature slice

Create a cohesive package `features.<feature>.{domain,app,adapter}`:

1. **`domain`**: Implement pure Java 27 value-object `record` types (`InvalidValueException` on invalid caller values), the aggregate extending `AggregateRoot<ID>` (private constructor, named creation factory, `reconstitute(*Snapshot)`, business transition methods, `onPersisted(...)`), `sealed` domain events, and the `*Repository` interface (every method taking `TenantId`).
2. **`app`**: Define `*Authorities`, `*Operation implements OperationCode`, inbound command/query `record` types, outbound `*View` `record` (never exposing `tenantId` or secrets), optional `*QueryRepository` for read projections, and `@Service *UseCases` orchestrating `CommandTemplate`, `QueryTemplate`, `CacheStore`, and `AfterCommitExecutor`.
3. **`adapter`**: Add **package-private** `Jdbc*Repository` (using `TenantJdbcSupport`), `*Controller` (using `@CurrentCaller AuthenticatedCaller`), and `*RouteAuthorization` (`implements ApiRouteAuthorization`).
4. **Local authorities & migration**: Add `src/main/resources/db/migration/V<N>__*.sql` and grant any new local dev/test authorities in `conf/application-dev.yml` and `src/test/resources/application-test.yml`.

## Add a repository operation

Declare the port method with `TenantId` as its first parameter:

```java
Optional<User> findByEmail(TenantId tenantId, String email);
```

Implement it in `Jdbc*Repository` through `TenantJdbcSupport` so null tenants fail closed and `:tenantId` is always bound:

```java
return tenantJdbc.sql(tenantId,
                "SELECT " + SELECT_COLUMNS + " FROM t_user WHERE tenant_id = :tenantId AND email = :email")
        .param("email", email.trim())
        .query(AGGREGATE_ROW_MAPPER)
        .optional();
```

For aggregate updates, always use `tenantJdbc.updateWithOptimisticLock(tenantId, updateStatement)` with `WHERE id = :id AND tenant_id = :tenantId AND version = :expectedVersion`.

## Add a database migration

Place new Flyway migrations under:

```text
src/main/resources/db/migration/V<N>__<description>.sql
```

Never modify an applied migration or introduce `schema.sql`. Update SQL column lists, `RowMapper` projections, `*Snapshot` / `reconstitute(...)`, `*View`, and MySQL Testcontainers integration tests in the same change.

## Add an HTTP endpoint

Keep controllers thin and **package-private** inside `features.<feature>.adapter`:

1. Accept `@Parameter(hidden = true) @CurrentCaller AuthenticatedCaller caller` and validated `@RequestBody @Validated` or `@Valid` command/query records.
2. Delegate to `*UseCases` in `features.<feature>.app` and return the `*View` / `PageResult<*View>` record (or `void`) directly.
3. Register route authority rules in the feature's `ApiRouteAuthorization` bean matching the authority checked by `CallerGuard` in `*UseCases`.
4. Never accept actor ID, tenant ID, or roles from request JSON/parameters, and never log secrets or raw request bodies.

## Verify the change

```bash
make agent-check SCOPE=fast   # Unit tests + self-healing ArchitectureBoundaryTest
make agent-check SCOPE=full   # Full gate including MySQL Testcontainers
```

See [testing guide](test-guide.md) and [verify-change](../.agents/skills/verify-change/SKILL.md) for contract-specific requirements.
