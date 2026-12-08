# Atom Archetype

[![Maven Central](https://img.shields.io/maven-central/v/io.github.archetom/atom-archetype.svg)](https://central.sonatype.com/artifact/io.github.archetom/atom-archetype)
[![CI](https://github.com/Archetom/atom-archetype/actions/workflows/ci.yml/badge.svg)](https://github.com/Archetom/atom-archetype/actions/workflows/ci.yml)
[![Java 27](https://img.shields.io/badge/Java-27-007396.svg)](https://openjdk.org/projects/jdk/27/)
[![Spring Boot 4.2](https://img.shields.io/badge/Spring%20Boot-4.2-6DB33F.svg)](https://spring.io/projects/spring-boot)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

[简体中文](README.md) | English

**Atom Archetype 3.0** is an **Agent-Native** Maven archetype for Java 27 and Spring Boot 4.2 Domain-Driven Design (DDD) applications.

Built specifically for AI Coding Agents rather than defensive hand-coding ceremony, 3.0 collapses 11 Maven modules, 5 DTO/VO/PO/Facade mapping hops, and Lombok/MapStruct/MyBatis black-box codegen into a **single Maven module with vertical feature slices (`platform` + `features.<name>`)**, **native Java 27 records**, **Spring `JdbcClient`**, and **self-healing ArchUnit bytecode guardrails** — while preserving 100% of explicit multi-tenancy, fail-closed authentication, pure aggregates, optimistic locking, and post-commit side-effect isolation.

## Versions

- **`3.0.0-SNAPSHOT` (`main` branch)**: Agent-Native single-module vertical-slice DDD baseline (Java 27, Spring Boot 4.2.0, Spring `JdbcClient`, zero Lombok/MapStruct/`atom-common`).
- **`2.3.0` (Maven Central stable)**: Previous 11-module + MyBatis-Plus + gRPC baseline (Java 27, Spring Boot 4.1.2). See the [upgrade guide](docs/upgrade-guide.md).

## Why Agent-Native 3.0?

| Architectural choice | Agent benefit |
|---|---|
| **Single Maven module + vertical slices (`features.<name>`)** | High context locality (~12 cohesive files per feature instead of ~38 scattered across 11 modules) and fast single-module Maven test feedback |
| **Zero black-box codegen (pure Java 27 `record` + `sealed`)** | No Lombok, MapStruct, or external `atom-common` jar; every contract (`PageResult`, `ApiError`, `ErrorCode`) is transparent in-repo Java source |
| **Spring `JdbcClient` + Lightweight CQRS** | Writes enforce aggregate invariants and `version` optimistic locking via `TenantJdbcSupport`; reads project SQL directly to immutable `record` views |
| **Self-healing bytecode guardrails** | `ArchitectureBoundaryTest` enforces domain purity, package-private adapters, cross-feature isolation, and mandatory `TenantId` parameters on every repository method, emitting actionable `Fix:` instructions |
| **Built-in Agent workflows & JSON gates** | Ships `AGENTS.md`, `llms.txt`, 5 `.agents/skills/` workflows, and `make agent-check` with structured JSON reporting |

## Quick start (3.0)

Requires JDK 27, Maven 3.10.0+, and Docker.

```bash
CI=false make demo
cd target/generated-projects/atom-demo

# Fast unit tests + ArchitectureBoundaryTest (no Docker required)
make agent-check SCOPE=fast

# Start MySQL and run under the dev profile
docker compose up -d mysql
ATOM_SECURITY_TRUSTED_HEADER_ENABLED=true \
  sh ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

Remove the bundled `features.user` sample slice while retaining `platform.*` and all Agent Skills:

```bash
make clean-sample
```

## Generated structure

```text
src/main/java/<package>/
├── Bootstrap.java
├── platform/                  # Reusable foundation (domain, contract, security, usecase, persistence, cache, web)
└── features/
    └── user/                  # Vertical business slice (removed cleanly by make clean-sample)
        ├── domain/            # Pure Java 27 aggregate, Snapshot, value-object records, events, Repository port
        ├── app/               # Command/Query/View records, authorities, read port, UserUseCases
        └── adapter/           # Package-private UserController, UserRouteAuthorization, JdbcUserRepository
```

## Documentation

- [Getting started](docs/getting-started.md)
- [Architecture and boundary rules](docs/architecture.md)
- [Naming conventions](docs/naming-conventions.md)
- [AI engineering workflow](docs/ai-engineering.md)
- [Offline agent benchmark](benchmarks/README.md)
- [Upgrade guide](docs/upgrade-guide.md)
- [Troubleshooting](docs/troubleshooting.md)
- [Changelog](CHANGELOG.md)

## License

[MIT](LICENSE)
