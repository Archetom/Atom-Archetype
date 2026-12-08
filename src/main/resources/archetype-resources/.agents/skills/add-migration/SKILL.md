---
name: add-migration
description: Add a Flyway SQL migration under src/main/resources/db/migration and align TenantJdbcSupport queries, aggregate Snapshot reconstruction, and MySQL upgrade tests.
---

# Add a migration

Use [application invariants](../../../AGENTS.md#domain-persistence-and-transactions), the [migration workflow](../../../docs/usage-guide.md#add-a-database-migration), and [persistence testing](../../../docs/test-guide.md#persistence).

1. Inspect existing migrations in `src/main/resources/db/migration/`. Add the next `V<N>__<description>.sql`; never edit an applied migration, and never add `schema.sql` or test-only DDL initializers.
2. Evaluate existing-row defaults/backfills, nullability, indexes, and tenant-scoped unique constraints (`UNIQUE (tenant_id, ...)`). Do not drop columns or delete data without explicit authorization.
3. Align every persistence touchpoint in one change:
   - SQL `INSERT`, `UPDATE` (preserving `WHERE id = :id AND tenant_id = :tenantId AND version = :expectedVersion` via `TenantJdbcSupport.updateWithOptimisticLock`), and `SELECT` column lists in `features.<feature>.adapter.Jdbc*Repository`.
   - Aggregate `*Snapshot` record, `reconstitute(...)`, and domain behavior (only when the column represents domain state).
   - Lightweight read-projection `RowMapper` and `*View` record when exposed to queries.
4. Add unit tests for snapshot reconstruction (preserving `version` without raising events) and MySQL Testcontainers integration tests verifying fresh migration, pre-existing row upgrade defaults, full round-trip persistence, tenant isolation, and optimistic locking.
5. Run `make agent-check SCOPE=full` from the generated project root (or archetype root when editing templates). Report blocked coverage explicitly if Docker is unavailable.

Acceptance: empty-DB and existing-row upgrades succeed; SQL mappings, snapshots, and views stay consistent; tenant isolation and optimistic locking hold under MySQL Testcontainers.
