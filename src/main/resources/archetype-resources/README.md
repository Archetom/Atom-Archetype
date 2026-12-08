#set( $h2 = '##' )
# ${artifactId}

[English](README.en.md)

`${artifactId}` 基于 Java 27 和 Spring Boot 4.2，由 Atom Archetype 3.0 生成，采用面向 AI Coding Agent 优化的**单模块 + 垂直业务切片（Vertical-Slice DDD）**架构，内置一套完整的多租户用户管理示例。

生成坐标：`${groupId}:${artifactId}:${version}`。若不需要内置示例，请运行 `make clean-sample`。

$h2 环境要求

- JDK 27
- 内置 Maven Wrapper（或系统 Maven 3.10.0+）
- Docker 与 Docker Compose（用于本地 MySQL 及 Testcontainers 集成测试）
- Make（可选）

Redis 默认关闭，不是编译或启动应用的必要条件。

$h2 快速开始

启动本地 MySQL 并构建项目：

```bash
docker compose up -d mysql
CI=false sh ./mvnw clean package
```

使用 `dev` profile 启动应用（按需开启本地调试身份头）：

```bash
ATOM_SECURITY_TRUSTED_HEADER_ENABLED=true \
  sh ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

调用需要认证的开发接口：

```bash
curl \
  -H 'X-Dev-User-Id: 1' \
  -H 'X-Dev-Tenant-Id: 1' \
  http://localhost:8080/api/v1/users
```

开发环境的 API 文档地址为 `http://localhost:8080/swagger-ui/index.html`，健康检查端点为 `http://localhost:8080/actuator/health`。

$h2 常用命令

| 命令 | 用途 |
|---|---|
| `make compile` | 编译项目 |
| `make test` | 运行不依赖 Docker 的单元测试与 `ArchitectureBoundaryTest` |
| `make integration-test` | 使用 MySQL Testcontainers 运行完整集成测试 |
| `make agent-check` | Agent 标准验收入口（支持 `SCOPE=fast\|full\|docs\|affected`） |
| `make infra-up` | 启动本地 MySQL 和 Redis |
| `make run` | 使用 `dev` profile 启动应用 |
| `make clean-sample` | 一键移除 `features.user` 示例切片 |

$h2 项目结构

单 Maven 模块内按职责划分为不可变平台底座 `platform` 与高内聚业务切片 `features.<name>`：

| 包路径 | 职责 |
|---|---|
| `platform.domain` | 纯 Java 27 领域基类（`AggregateRoot`、`DomainEvent`、`DomainError`、`TenantId`） |
| `platform.contract` | 框架中立契约（`PageResult`、`ApiError`、`ErrorCode`、`AppException`） |
| `platform.security` | `AuthenticatedCaller`、`CallerGuard`、`@CurrentCaller`、Bearer JWT 与受保护开发头认证 |
| `platform.usecase` | 函数式 `CommandTemplate`、`QueryTemplate` 与 `AfterCommitExecutor` |
| `platform.persistence` | 强制绑定 `TenantId` 与乐观锁校验的 `TenantJdbcSupport`（基于 Spring `JdbcClient`） |
| `platform.cache` | 强制租户隔离的 `CacheStore`、`NoOpCacheStore` 与 `RedisCacheStore` |
| `platform.web` | `SecurityConfig`、`RestExceptionAdvice`、`RequestIdFilter` 与 `OpenApiConfig` |
| `features.<name>.domain` | 纯 Java 27 聚合根、值对象 `record`、领域事件与仓储端口（零框架依赖） |
| `features.<name>.app` | 命令/查询/视图 `record`、权限常量、轻量读端口与 `UseCases` 编排 |
| `features.<name>.adapter` | **包级私有**的 REST Controller、路由授权与 `Jdbc*Repository` 实现 |

边界由 `ArchitectureBoundaryTest` 在字节码层自动守护（包含 `TenantId` 参数签名强校验与自愈修复提示），详见 [架构文档](docs/architecture.md)。

$h2 配置

- `conf/application.yml`：各环境共享默认配置。
- `conf/application-dev.yml`：本地开发配置。
- `src/test/resources/application-test.yml`：测试专用配置，绝不打入生产 Jar。
- `conf/application-prod.yml`：生产配置（强制环境变量提供数据源凭据，永久禁用 `X-Dev-*` 请求头）。

Flyway 迁移脚本位于 `src/main/resources/db/migration/`。完整的安全、JWT、数据库与缓存说明见 [配置指南](docs/configuration.md)。

$h2 测试与移除示例

```bash
CI=false sh ./mvnw test   # 极速单测 + ArchUnit 字节码守卫（无需 Docker）
CI=true sh ./mvnw test    # 含 MySQL Testcontainers 全链路集成测试
make clean-sample         # 移除内置 features.user 示例切片，保留全部底座与 Agent Skills
```

$h2 文档

- [Agent 协作规范](AGENTS.md)
- [架构与不变量](docs/architecture.md)
- [HTTP API 参考](docs/api-reference.md)
- [开发流程](docs/usage-guide.md)
- [配置与安全](docs/configuration.md)
- [对象分层与命名](docs/object-layering.md)
- [测试指南](docs/test-guide.md)

$h2 许可证

MIT，详见 [LICENSE](LICENSE)。
