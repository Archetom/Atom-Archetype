---
name: create-feature
description: Implement or change a business use case inside a vertical feature slice (features.<name>.{domain,app,adapter}) using pure Java 27 records, aggregates, and TenantJdbcSupport.
---

# Create a feature

Use [AGENTS.md](../../../AGENTS.md) for mandatory boundaries and [development workflow](../../../docs/usage-guide.md) for extension patterns. Inside the archetype source tree, edit templates and run the repository root's verification commands.

1. Clarify the actor, required authority, verified tenant scope, business outcome, rejected cases, and domain facts. Check [domain contracts](../../../docs/domain/README.md) when present; confirm ambiguous product rules before enforcing them.
2. Keep changes localized to `features.<feature>.{domain,app,adapter}`:
   - `domain`: pure Java 27 aggregate transitions, value-object `record` validation (`InvalidValueException`), `sealed` events, and `*Repository` write/load ports (every method takes `TenantId`).
   - `app`: command/query/view `record` contracts, authority constants, `OperationCode` enum, optional `*QueryRepository` read-projection port, and `@Service *UseCases` using `CommandTemplate` / `QueryTemplate` and `AfterCommitExecutor`.
   - `adapter`: **package-private** `*Controller` (`@CurrentCaller`), `*RouteAuthorization`, and `Jdbc*Repository` (injecting `TenantJdbcSupport`, never raw `JdbcClient`).
3. Implement aggregate invariants and rejected transitions first when state mutates. For read-only views or lists, project directly to a tenant-safe `record` view rather than forcing aggregate reconstruction. Do not introduce Lombok, MapStruct, single-implementation `*Service` interfaces, `*VO` intermediaries, or `ThreadLocal`.
4. If persisted schema changes, follow [add-migration](../add-migration/SKILL.md). If HTTP routes change, follow [add-api](../add-api/SKILL.md).
5. Test at the lowest sufficient layer (`domain` JUnit -> `app` unit tests -> MySQL Testcontainers integration tests), covering unauthorized callers, cross-tenant isolation, and optimistic-lock conflicts.
6. Run required checks via [verify-change](../verify-change/SKILL.md). Read any `Fix:` hint from `ArchitectureBoundaryTest` if a static boundary fails.

Acceptance: the vertical slice works end to end; invalid/unauthorized/cross-tenant cases fail closed; no unused wrapper or prohibited codegen was added; required checks pass or are explicitly reported as blocked.
