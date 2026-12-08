---
name: verify-change
description: Select and execute verification scopes for this generated single-module DDD application or its archetype templates, reporting exact outcomes and blocked checks.
---

# Verify a change

Locate the workspace root and read its `AGENTS.md`. A directory containing `src/main/resources/META-INF/maven/archetype-metadata.xml` is the archetype repository; otherwise `pom.xml` + `src/main/java` is a generated application.

1. Choose required checks from the changed contract below. When uncertain, run `make agent-check` (defaults to `SCOPE=full`, requiring Docker).
2. `make agent-check SCOPE=affected` conservatively narrows only prose edits (`docs`) or isolated non-sensitive unit-test edits within a single feature's `domain` or `app` test slice (`fast`); production code, adapters, migrations, POMs, cross-slice edits, and sensitive keywords select `full`. Always verify process exit code and stdout JSON (`status`, `selectedScope`, `checks`), never Maven log text alone.

| Changed contract | Required evidence |
| --- | --- |
| Repository prose | Local links, facts, and `make agent-check SCOPE=docs` |
| Generated prose / Skills | Archetype root `make agent-check SCOPE=generate`; verify links, byte identity of unfiltered files, and zero unresolved Velocity markers |
| Template Java, POM, config, metadata | Archetype root `make agent-check SCOPE=fast` (or `full` when runtime DB/auth/tx contracts change) |
| Domain / app unit logic | `make agent-check SCOPE=fast` (`CI=false sh ./mvnw test`, including `ArchitectureBoundaryTest`) |
| HTTP API, security, persistence, migration, tx, cache, events | `make agent-check SCOPE=full` (`CI=true sh ./mvnw test` with MySQL Testcontainers) |
| Sample cleanup (`clean.sh`) | Run `make clean-sample` twice on a disposable project, `bash scripts/check-clean-sample.sh`, and `CI=true sh ./mvnw clean test` |

3. Repair defects at their root contract; if `ArchitectureBoundaryTest` fails, follow its `Fix:` message. Never weaken security, tenant predicates, or assertions to pass a check.
4. Report exact commands, directory, scope, passed checks, and any blocked checks (such as missing JDK or Docker) with the specific runtime behavior left unverified. See [testing guide](../../../docs/test-guide.md).
