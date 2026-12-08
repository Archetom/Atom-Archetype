# AI engineering workflow

Atom Archetype 3.0 is built **Agent-First**: single-module vertical slices minimize context hopping, pure Java 27 records remove annotation-processor black boxes, and self-healing ArchUnit bytecode assertions give coding agents immediate repair instructions. It adds no runtime AI SDK dependency to generated services.

## Entry points and scope

Repository maintenance starts at the root [AGENTS.md](../AGENTS.md). Generated application development starts at [the generated application guide](../src/main/resources/archetype-resources/AGENTS.md), indexed by `llms.txt`.

Five task-specific workflows ship under `.agents/skills/` in every generated project (and survive `make clean-sample`):
- [create-feature](../src/main/resources/archetype-resources/.agents/skills/create-feature/SKILL.md)
- [add-api](../src/main/resources/archetype-resources/.agents/skills/add-api/SKILL.md)
- [add-migration](../src/main/resources/archetype-resources/.agents/skills/add-migration/SKILL.md)
- [review-architecture](../src/main/resources/archetype-resources/.agents/skills/review-architecture/SKILL.md)
- [verify-change](../src/main/resources/archetype-resources/.agents/skills/verify-change/SKILL.md)

## Verification entry point

Run `make agent-check SCOPE=<scope>` from either the archetype repository root or a generated project root (`full` by default):

| Scope | Archetype repository | Generated application |
| --- | --- | --- |
| `docs` | Staged/unstaged Git whitespace check; review facts and links | Same; blocked (exit 2) without an independent Git root |
| `generate` | `make demo` (installs archetype and runs `verify.groovy` IT) | Not supported (exit 2) |
| `fast` | Script contract tests, `make demo`, generated compile, then `clean-sample` twice + `CI=false clean test` | `CI=false` unit tests + `ArchitectureBoundaryTest` (no Docker) |
| `full` | All `fast` gates plus MySQL Testcontainers (`CI=true`) on both the generated demo and cleaned scaffold | `fast` suite followed by `CI=true` MySQL Testcontainers integration suite |
| `affected` | Repository prose -> `docs`; template prose/Skills -> `generate`; code/config -> `full` | Application prose -> `docs`; isolated non-sensitive unit-test edits in a single `features.<name>.(domain\|app)` slice -> `fast`; all other changes -> `full` |

Standard output emits one structured JSON report (`status`, `context`, `scope`, `selectedScope`, `selectedModules`, `selectionReason`, `durationMs`, `exitCode`, `reportPaths`, `checks`), while Maven/command logs stream to stderr. Fresh Surefire/Failsafe XML reports are snapshotted per check; exit code 0 without fresh XML reports fails with exit code 3.

## Self-healing bytecode guardrails

`ArchitectureBoundaryTest` enforces six Agent-Native invariants at bytecode level and attaches a `Fix:` instruction to every violation:
1. Pure Java 27 `domain` and framework-neutral `platform.contract` packages, plus zero public `set*` mutators on aggregates.
2. Inward-only dependencies (`adapter -> app -> domain`) and controller delegation to `app` use cases.
3. Cross-feature encapsulation (`features.A` cannot import `features.B.adapter` or `features.B.domain.*Repository`).
4. Mandatory `TenantId` parameter on every feature `*Repository` / `*QueryRepository` port and `@Repository` adapter method, plus prohibition of raw `JdbcClient`/`JdbcTemplate`/`DataSource` outside `TenantJdbcSupport`.
5. Package-private visibility on all `features.<name>.adapter` top-level classes.
6. Prohibition of Lombok, MapStruct, and `ThreadLocal`.

## Offline task benchmark

The maintainer-only [benchmark suite](../benchmarks/README.md) evaluates three end-to-end tasks (`add-api`, `domain-invariant`, `persistence-change`) against independent acceptance tests and `BenchmarkArchitectureTest`, with automated positive/mutant calibration (`reference_solutions.py`).
