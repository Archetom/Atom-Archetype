---
name: review-architecture
description: Audit changes for DDD boundary leaks, missing TenantId scope, broken aggregate invariants, transaction/after-commit bugs, or unnecessary boilerplate.
---

# Review architecture

Read [AGENTS.md](../../../AGENTS.md) and only the affected sections of [architecture](../../../docs/architecture.md) or [object layering](../../../docs/object-layering.md).

1. Check vertical-slice boundaries: pure Java 27 `domain`, framework-neutral `platform.contract`, inward `adapter -> app -> domain` dependencies, package-private feature adapters, no cross-feature `adapter`/`Repository` access, and zero Lombok / MapStruct / `ThreadLocal`.
2. Audit aggregate integrity: private constructors, named creation factories, `reconstitute(*Snapshot)` restoring `version` without events, no public `set*` mutators, and `InvalidValueException` (400) vs `IllegalArgumentException` (500) separation.
3. Audit security and multi-tenancy end to end: `@CurrentCaller` resolution, matching `ApiRouteAuthorization` and `CallerGuard` authorities, `TenantId` required on every repository/query/cache call, `TenantJdbcSupport` SQL predicates (`tenant_id = :tenantId`), and PII/secret redaction in views, logs, and errors.
4. Audit transactions and side effects: CPU/IO preparation outside `CommandTemplate` write transactions, cache short-circuiting before `QueryTemplate` read transactions, `updateWithOptimisticLock` version checks, and independent `AfterCommitExecutor` callbacks for events vs cache mutations.
5. Challenge accidental complexity: flag single-implementation `*Service` interfaces, duplicate `*VO`/`*DTO` layers, or speculative repository methods not consumed by any current use case.
6. Run `make agent-check SCOPE=fast` for static/unit verification and `SCOPE=full` when persistence, security, transactions, cache, or events are touched.

Report findings with severity, file/line, concrete failure scenario, and minimal repair. Never treat static ArchUnit passage alone as proof of runtime SQL or auth correctness.
