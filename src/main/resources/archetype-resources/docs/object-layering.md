# Object layering and naming

Atom 3.0 eliminates duplicate DTO/VO/PO/Facade hops and black-box code generators in favor of explicit Java 27 `record` types, pure aggregates, and package-private adapters.

## Object roles

| Role | Package | Representation | Example |
| --- | --- | --- | --- |
| Inbound command / query | `features.<name>.app` | Java `record` with Bean Validation constraints (no identity/tenant fields) | `CreateUserCommand`, `UserQuery` |
| Outbound read view | `features.<name>.app` | Immutable Java `record` (omits `tenantId` & secrets, masks PII, offers `static from(Aggregate)`) | `UserView` |
| Paginated / error envelope | `platform.contract` | Framework-neutral Java `record` | `PageResult<UserView>`, `ApiError` |
| Verified caller | `platform.security` | Server-resolved `record` injected via `@CurrentCaller` | `AuthenticatedCaller` |
| Aggregate root | `features.<name>.domain` | `final class` extending `AggregateRoot<ID>`, private constructor, no `set*` methods | `User` |
| Reconstruction snapshot | `features.<name>.domain` | Nested or package `record` passed to `reconstitute(...)` | `User.UserSnapshot` |
| Value object | `platform.domain` / `features.<name>.domain` | Java `record` validating invariants in its compact constructor | `TenantId`, `UserId`, `Email`, `PhoneNumber` |
| Domain event | `features.<name>.domain` | `sealed interface` + `record` implementations of `DomainEvent` | `UserEvent.UserCreatedEvent` |

## Data flow without redundant mapping hops

```text
Command (write):
  HTTP JSON -> CreateUserCommand (record) -> UserUseCases -> User (aggregate)
            -> JdbcUserRepository (TenantJdbcSupport SQL) -> MySQL
            -> UserView.from(saved) -> HTTP 200 JSON

Query (lightweight CQRS read):
  HTTP query -> UserQuery (record) -> UserUseCases -> UserQueryRepository
             -> JdbcUserRepository (SQL RowMapper -> UserView record) -> HTTP 200 JSON
```

- No `*Facade` / `*FacadeImpl` or single-implementation `*Service` / `*ServiceImpl` pairs.
- No separate `*VO` vs `*Response` or `*PO` vs `*Snapshot` duplication.
- No Lombok (`@Data`, `@Builder`, `@Slf4j`) or MapStruct (`@Mapper`).

## Naming and visibility conventions

| Element | Convention | Visibility |
| --- | --- | --- |
| Application orchestration | `*UseCases` in `features.<name>.app` | `public` |
| Authority constants | `*Authorities` in `features.<name>.app` | `public final` |
| Operation codes | `*Operation implements OperationCode` in `features.<name>.app` | `public enum` |
| Aggregate persistence port | `*Repository` in `features.<name>.domain` (every method takes `TenantId`) | `public interface` |
| Read-projection port | `*QueryRepository` in `features.<name>.app` (every method takes `TenantId`) | `public interface` |
| HTTP controller | `*Controller` in `features.<name>.adapter` | **package-private** |
| Route authorization | `*RouteAuthorization` in `features.<name>.adapter` | **package-private** |
| JDBC repository adapter | `Jdbc*Repository` in `features.<name>.adapter` | **package-private** |

## Error classification

| Exception | Meaning | HTTP status |
| --- | --- | --- |
| `InvalidValueException` | Value object rejected caller-supplied input (`PARAMETER_INVALID`) | `400 Bad Request` |
| `NonRetryableAppException(AUTHENTICATION_REQUIRED)` | Missing or unverified caller | `401 Unauthorized` |
| `NonRetryableAppException(ACCESS_DENIED)` | Authenticated caller lacks required authority | `403 Forbidden` |
| `DomainException(NOT_FOUND)` (e.g. `UserNotFoundException`) | Aggregate missing or soft-deleted in caller's tenant | `404 Not Found` |
| `DomainException(ALREADY_EXISTS)` / `AggregateVersionConflictException` | Unique constraint or optimistic-lock conflict | `409 Conflict` |
| `DomainException(RULE_VIOLATION)` (e.g. `UserDomainException`) | Business state transition rejected | `422 Unprocessable Content` |
| `IllegalArgumentException` / `IllegalStateException` | Broken server invariant or bug (e.g. null `TenantId`); details masked in response | `500 Internal Server Error` |
