# Naming conventions

Atom Archetype 3.0 uses concise Java 27 names that make architectural ownership immediately obvious to both humans and AI Coding Agents without redundant DTO/VO/PO/Facade suffixes.

## Boundary and application types (`platform.contract` & `features.<name>.app`)

| Pattern | Role | Example |
|---|---|---|
| `*Command` (`record`) | State-changing inbound input contract (no caller/tenant fields) | `CreateUserCommand` |
| `*Query` (`record`) | Read/filter inbound input contract | `UserQuery` |
| `*View` (`record`) | Tenant-safe, PII-masked outbound read representation | `UserView` |
| `PageResult<T>` (`record`) | Self-contained paginated response envelope | `PageResult<UserView>` |
| `ApiError` (`record`) | Stable HTTP 4xx/5xx error payload (`errCode`, `errMsg`, `requestId`) | `ApiError` |
| `AuthenticatedCaller` (`record`) | Verified server-side actor, tenant, and authorities | `AuthenticatedCaller` |
| `*UseCases` (`@Service`) | Concrete application use-case orchestrator (no single-impl interface) | `UserUseCases` |
| `*QueryRepository` (`interface`) | Lightweight CQRS read-projection port (every method takes `TenantId`) | `UserQueryRepository` |
| `*Authorities` | Feature authority constants shared by HTTP routes and `CallerGuard` | `UserAuthorities` |
| `*Operation` (`enum`) | `OperationCode` identifiers for structured logging and error codes | `UserOperation` |

## Domain types (`platform.domain` & `features.<name>.domain`)

| Pattern | Rule | Example |
|---|---|---|
| Aggregate root | Ubiquitous-language noun extending `AggregateRoot<ID>`, no public setters | `User` |
| `*Snapshot` (`record`) | Complete persisted fields passed to `reconstitute(...)` | `User.UserSnapshot` |
| Value object (`record`) | Domain concept validating input in compact constructor (`InvalidValueException`) | `TenantId`, `UserId`, `Email`, `PhoneNumber` |
| `*Policy` | Stateless business rule validation | `PasswordPolicy` |
| `*Repository` (`interface`) | Aggregate persistence port (every method takes `TenantId` first) | `UserRepository` |
| `*Event` (`sealed` + `record`) | Past-tense domain fact implementing `DomainEvent` | `UserEvent.UserCreatedEvent` |
| `*Exception` | Specific domain rejection extending `DomainException` | `UserDomainException`, `UserNotFoundException` |

## Adapter and platform types (`features.<name>.adapter` & `platform.*`)

Feature adapter classes are **package-private** (no `public` modifier):

| Pattern | Role | Example |
|---|---|---|
| `*Controller` | Package-private `@RestController` using `@CurrentCaller` | `UserController` |
| `*RouteAuthorization` | Package-private `ApiRouteAuthorization` bean | `UserRouteAuthorization` |
| `Jdbc*Repository` | Package-private `@Repository` using `TenantJdbcSupport` | `JdbcUserRepository` |
| `CommandTemplate` / `QueryTemplate` | Functional transaction and `CallerGuard` execution templates | `CommandTemplate` |
| `TenantJdbcSupport` | Fail-closed tenant-bound `JdbcClient` helper and optimistic-lock checker | `TenantJdbcSupport` |
