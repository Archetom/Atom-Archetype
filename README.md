# Atom Archetype

[![Maven Central](https://img.shields.io/maven-central/v/io.github.archetom/atom-archetype.svg)](https://central.sonatype.com/artifact/io.github.archetom/atom-archetype)
[![CI](https://github.com/Archetom/atom-archetype/actions/workflows/ci.yml/badge.svg)](https://github.com/Archetom/atom-archetype/actions/workflows/ci.yml)
[![Java 27](https://img.shields.io/badge/Java-27-007396.svg)](https://openjdk.org/projects/jdk/27/)
[![Spring Boot 4.2](https://img.shields.io/badge/Spring%20Boot-4.2-6DB33F.svg)](https://spring.io/projects/spring-boot)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

简体中文 | [English](README.en.md)

**Atom Archetype 3.0** 是专为 **AI Coding Agent** 打造的 Java 27 + Spring Boot 4.2 领域驱动设计（DDD）脚手架。

在告别纯手写代码的 Agent 时代，3.0 彻底砍掉了“为防人类偷懒而设”的 11 个物理 Maven 子模块、5 层 DTO/VO/PO/Facade 搬运以及 Lombok / MapStruct / MyBatis XML 编译黑盒；同时 **100% 保留并强化了核心正确性不变量**：纯净领域模型、显式 `AuthenticatedCaller` 与 `TenantId` 租户隔离、Fail-Closed 鉴权、乐观锁、事务后副作用隔离，以及**自带修复提示（`Fix:`）的 ArchUnit 字节码守卫**。

## 版本说明

- **`3.0.0-SNAPSHOT`（当前 `main` 分支）**：Agent-Native 单模块垂直切片架构（Java 27、Spring Boot 4.2.0、Spring `JdbcClient`、零 Lombok/MapStruct/外部 `atom-common` 依赖）。
- **`2.3.0`（Maven Central 稳定版）**：上一代 11 模块 + MyBatis-Plus + gRPC 架构（Java 27、Spring Boot 4.1.2）。版本差异与迁移说明见 [升级指南](docs/upgrade-guide.md)。

## 3.0 核心设计理念

| 设计决策 | 为什么专为 Agent 而生？ |
|---|---|
| **单 Maven 模块 + 垂直业务切片（`features.<name>`）** | 一个业务特性的 `domain`、`app`、`adapter` 全部内聚在同一目录下（~12 个文件替代原 ~38 个跨模块文件），上下文局部性极高，Maven 编译与单测秒级启动 |
| **零黑盒代码生成（纯 Java 27 `record` + `sealed`）** | 移除 Lombok、MapStruct 和外部 `atom-common` 二方包，所有契约（`PageResult`、`ApiError`、`ErrorCode`）源码在仓内 100% 可见，编译报错行号绝对精准 |
| **Spring `JdbcClient` + 轻量 CQRS** | 写路径走聚合根 + `TenantJdbcSupport` 乐观锁；读路径允许显式 SQL 直接投影为只读 `record` 视图，无 ORM 魔法与隐式 SQL 改写 |
| **字节码级多租户锁死与自愈报错** | `ArchitectureBoundaryTest` 在字节码层强制校验每个业务仓储方法必须接收 `TenantId`、适配器必须包级私有、领域层零框架依赖，且每条报错均附带 `Fix:` 修复指令 |
| **内置 Agent 工程底座** | 生成项目自带精简 `AGENTS.md`、`llms.txt`、5 个 `.agents/skills/` 工作流以及输出结构化 JSON 报告的 `make agent-check` |

## 快速开始（3.0）

需要 JDK 27、Maven 3.10.0+ 与 Docker（用于本地 MySQL 和 Testcontainers 集成测试）。

### 1. 本地安装并生成示例工程

```bash
CI=false make demo
cd target/generated-projects/atom-demo
```

### 2. 启动与验证

```bash
# 极速单测 + ArchUnit 字节码边界守卫（无需 Docker）
make agent-check SCOPE=fast

# 启动本地 MySQL 并以 dev 模式运行
docker compose up -d mysql
ATOM_SECURITY_TRUSTED_HEADER_ENABLED=true \
  sh ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

移除内置 `features.user` 示例切片（完整保留 `platform.*` 底座、安全配置与 Agent Skills）：

```bash
make clean-sample
```

## 生成项目结构

```text
src/main/java/<package>/
├── Bootstrap.java
├── platform/                  # 不可变框架底座（domain, contract, security, usecase, persistence, cache, web）
└── features/
    └── user/                  # 垂直业务切片（clean-sample 一键清理）
        ├── domain/            # 纯 Java 27 聚合根、Snapshot、值对象 record、领域事件、Repository 端口
        ├── app/               # Command/Query/View record、权限常量、轻量读端口、UserUseCases
        └── adapter/           # 包级私有 UserController、UserRouteAuthorization、JdbcUserRepository
```

## AI 工程工作流与 Benchmark

- **5 个内置 Agent Skills**：[create-feature](src/main/resources/archetype-resources/.agents/skills/create-feature/SKILL.md)、[add-api](src/main/resources/archetype-resources/.agents/skills/add-api/SKILL.md)、[add-migration](src/main/resources/archetype-resources/.agents/skills/add-migration/SKILL.md)、[review-architecture](src/main/resources/archetype-resources/.agents/skills/review-architecture/SKILL.md)、[verify-change](src/main/resources/archetype-resources/.agents/skills/verify-change/SKILL.md)。
- **统一验证门禁**：`make agent-check SCOPE=fast|full|docs|affected`（详见 [AI 工程工作流](docs/ai-engineering.md)）。
- **离线评测集（`benchmarks/`）**：覆盖 [add-api](benchmarks/scenarios/add-api/task.md)、[domain-invariant](benchmarks/scenarios/domain-invariant/task.md)、[persistence-change](benchmarks/scenarios/persistence-change/task.md) 三类真实业务演进任务与独立验收测试（详见 [Benchmark 说明](benchmarks/README.md)）。

## 文档

- [快速上手](docs/getting-started.md)
- [架构与边界规则](docs/architecture.md)
- [命名与对象分层](docs/naming-conventions.md)
- [AI 工程工作流](docs/ai-engineering.md)
- [升级指南](docs/upgrade-guide.md)
- [故障排查](docs/troubleshooting.md)
- [变更记录](CHANGELOG.md)

## 许可证

[MIT](LICENSE)
