# Changelog

All notable architecture, compatibility, and security changes are documented here. Atom Archetype follows semantic versioning for generated-project contracts.

## [Unreleased] — 3.0.0-SNAPSHOT (Agent-Native Architecture)

### Added

- `TenantJdbcSupport` (`platform.persistence`) wrapping Spring `JdbcClient` with mandatory `TenantId` binding, generated-key extraction, optimistic-lock `version` checks, and unique-constraint helper translation
- `@CurrentCaller` Spring MVC argument resolver injecting verified `AuthenticatedCaller` instances directly into package-private controllers without a `Facade` intermediary
- functional `CommandTemplate` and `QueryTemplate` in `platform.usecase` supporting pre-transaction `prepare`, cache short-circuiting without borrowing a DB connection, and independent `REQUIRES_NEW` / `REPEATABLE_READ` transactions
- self-contained `PageResult<T>`, `ApiError`, `ErrorCode`, and `AppException` Java 27 contracts in `platform.contract`, eliminating the external `atom-common` binary dependency
- bytecode-enforced `TenantId` parameter checks on all feature repository ports/adapters, package-private adapter checks, cross-feature encapsulation rules, Lombok/MapStruct/`ThreadLocal` prohibitions, and actionable `Fix:` self-healing messages in `ArchitectureBoundaryTest`
- lightweight CQRS read-projection port (`UserQueryRepository`) projecting SQL directly to immutable `UserView` records

### Changed

- **breaking:** collapse the 11-module Maven reactor into a single-module vertical-slice layout (`platform.*` + `features.<name>.{domain,app,adapter}`)
- **breaking:** replace MyBatis-Plus, Mapper XML, `*PO`, and MapStruct `*POConverter` with Spring `JdbcClient`, `TenantJdbcSupport`, and Java 27 `record` snapshots/views
- **breaking:** replace stateful anonymous `ServiceOperation` inner classes, `*Service`/`*ServiceImpl` single-implementation pairs, `*VO`, and `UserFacade`/`UserFacadeImpl` with concrete `*UseCases` returning typed `record` contracts directly from controllers
- upgrade generated applications to Spring Boot 4.2.1, bundle Apache Maven 3.10.3 in the checksum-pinned wrapper, refresh third-party/plugin releases (Groovy 6.0.1, Maven Script Interpreter 1.10, Maven Surefire/Failsafe 3.7.0, Versions Maven Plugin 2.26.0, Commons Codec 1.23.0, Commons Lang 3.22.0, Jackson 3.3.1/2.23.1, Jakarta XML Bind API 4.0.6, Hibernate Validator 9.2.0.Final, Logback 1.6.10, Lettuce 7.9.0.RELEASE, Flyway 13.15.0, Mockito 5.25.0, Awaitility 4.4.1, XMLUnit 2.14.1, SpringDoc OpenAPI 3.3.0, Guava 33.8.0-jre, Error Prone 2.54.0), pin Docker services to MySQL 26.10.0.1 and Redis 8.12.2-alpine, and align all Agent Skills, guides, verification scripts, and offline `benchmarks/` scenarios with the 3.0 vertical-slice architecture

### Removed

- **breaking:** remove Lombok, MapStruct, `lombok-mapstruct-binding`, MyBatis-Plus, external `io.github.archetom:atom-common`, and the bundled `infra/grpc` module

## [2.3.0] — 2026-10-29

### Added

- offline, commit-pinned business benchmarks with isolated candidate snapshots, independent API/domain/persistence acceptance tests, controlled Skills comparisons, and explicit unavailable cost metrics
- conservative `agent-check SCOPE=affected` selection, execution durations and exit codes, and retained snapshots of actual Maven test reports
- generated, tool-neutral skills for feature delivery, HTTP APIs, migrations, architecture review, and change verification; concise domain-contract guidance distinguishes example facts, assumptions, and executable invariants
- `make agent-check` in both the archetype and generated application, with explicit verification scopes, process-based JSON results, and a Docker-required full gate
- generation regression checks for engineering-file inclusion, unfiltered byte preservation, and relative documentation links
- bytecode guards and positive/negative regression fixtures for Domain infrastructure access, inherited aggregate setters, annotated Controller bypasses, and persistence object boundaries

### Changed

- upgrade generated projects to atom-common 1.2.0, aligning its Java 27 bytecode requirement with the existing development baseline
- keep the removable User domain contract under `docs/examples/`, leaving `docs/domain/` as a generic guide after sample cleanup
- **breaking:** raise the repository, generated-project, CI, and release toolchain baseline from Java 25 to Java 27 (non-LTS), and require Maven 3.10.0, matching the existing checksum-pinned wrapper
- upgrade Spring Boot from 4.1.0 to 4.1.2, including its Java 27-compatible Lombok 1.18.48 and updated Spring, Netty, Protobuf, and Testcontainers dependencies
- upgrade independently managed libraries to MyBatis-Plus 3.5.18, SpringDoc OpenAPI 3.2.0, ArchUnit 1.5.1, and Error Prone annotations 2.51.0
- upgrade third-party libraries beyond the Boot defaults: Commons Lang 3.21.0, gRPC Java 1.85.1, Jackson 3.2.4/2.22.4, Logback 1.6.6, Lettuce 7.9.0, SnakeYAML 2.7, and Gson 2.15.0; keep library families aligned through their BOM properties
- upgrade the database stack to Flyway 13.11.1, MySQL Connector/J 26.10.0, and HikariCP 7.1.0; pin generated Docker services to MySQL 26.10.0 and optional Redis 8.10.3
- retain MyBatis 3.5.19 as supplied by MyBatis-Plus 3.5.18: MyBatis 3.6.0 removes `MetaClass.forClass(Class, ReflectorFactory)` and fails application startup
- upgrade testing to JUnit 6.1.3, Mockito 5.24.0, Byte Buddy 1.18.16, JsonPath 3.0.0, and XMLUnit 2.14.0
- upgrade the archetype script interpreter to 1.9 and its Groovy modules to 6.0.0 so generation assertions can inspect Java 27 classes
- upgrade Maven Compiler to 3.16.0, Surefire/Failsafe to 3.6.1, and Install/Deploy to 3.2.0; align the generated Versions Plugin with 2.23.0
- document the Java 27 `2.3.0` release and migration from the Java 25 `2.2.0` baseline, including reference-project comparison for existing applications

## [2.2.0] — 2026-10-05

### Added

- HTTP bearer JWT authentication whenever a JWT decoder is configured (for example `spring.security.oauth2.resourceserver.jwt.issuer-uri`); HTTP and gRPC share one claim mapping (`atom.security.jwt.*`) to `ActorPrincipal`, and startup warns when no authentication is configured
- optional `infra/grpc` module that serves the facades over gRPC with Spring Boot's built-in gRPC support; the server is disabled by default (`atom.grpc.enabled=false`), authenticates every call with a bearer JWT mapped to `ActorPrincipal`, keeps the standard health service public, and maps stable application errors to gRPC statuses with a `google.rpc.ErrorInfo` reason
- generated projects pin `guava` and `error_prone_annotations` so atom-common and grpc-java pass dependency convergence

### Security

- generated projects manage Guava at `33.7.2-jre`, fixing uncontrolled memory allocation during native Java deserialization (GHSA-xxph-c9ww-hj94)
- **breaking:** facade contracts no longer accept `AuthenticatedCaller`, so they can be served over RPC without letting clients choose their identity, tenant, or authorities; `UserFacadeImpl` resolves the verified caller through the new `AuthenticatedCallerResolver`
- moved the generated test profile, which enables trusted development headers, to `start/src/test/resources` so it is never packaged into the application jar

### Changed

- value objects reject caller input with `InvalidValueException` (`DomainError.INVALID_VALUE`, HTTP 400); a bare `IllegalArgumentException` now signals a programming error and maps to HTTP 500
- **breaking:** moved `AuthenticatedCaller` from `api.context` to `application.security`, and `ActorPrincipal` from `infra/rest` to `infra/security`; `AuthenticatedCallerResolver` replaces `AuthenticatedCallerMapper`
- unexpected failures log the full exception at ERROR, including message and stack trace; public error responses still never expose internal details
- every HTTP response carries an `X-Request-Id` header, and log lines include the thread, request ID, and logger name; the request ID follows async event listeners
- added `ServiceOperation.resolveWithoutTransaction` so results such as cache hits are served before a transaction opens; User detail cache hits no longer borrow a database connection
- **breaking:** HTTP route authorities are declared by `ApiRouteAuthorization` beans instead of rules inside `SecurityConfig`; the sample `UserRouteAuthorization` and the use cases share the `UserAuthorities` constants, and `make clean-sample` deletes the sample rule instead of editing `SecurityConfig`
- **breaking:** `@Async` work runs on Spring Boot's application task executor, sized with `spring.task.execution.*`; the custom `task.executor.*` properties and `TaskExecutorProperties` are removed, and `TaskConfig` only adds the logging-context `TaskDecorator`
- the sample `t_user` migration names the hash column `password_hash` instead of `password`
- renamed `UserDomainService.encryptPassword` to `hashPassword`; `UserAlreadyExistsException.byUsername()`/`byEmail()` and `UserNotFoundException()` no longer take arguments they never used
- `UserFactory` validates the password policy before querying the repository for username and email uniqueness
- shared MyBatis-Plus and logging settings live once in `application.yml`; the test profile no longer overrides Jackson, transaction, or MyBatis-Plus settings, so integration tests run with the production configuration
- `make run` runs `start` with `-pl start -am spring-boot:run`, compiling the current sources without a prior `install`; only `start` is runnable
- integration tests start the MySQL image pinned in `docker-compose.yml`, and Dependabot no longer proposes MySQL major upgrades
- `infra/rest` declares `spring-boot-starter-validation` itself instead of relying on SpringDoc to bring a Bean Validation provider
- the archetype CI runs the fast suite during `install` and the Docker suite once; the no-op dependency analysis step is removed

### Fixed

- corrected the version guide to reflect that `2.0.0` is available from Maven Central
- keep the generic `DomainEventPublisherImpl` when `make clean-sample` removes the User sample
- report Spring MVC client errors, such as unknown routes (404) and unsupported methods (405), with their own status instead of HTTP 500
- treat stored rows that fail domain reconstruction as internal data-integrity failures rather than caller errors
- `make clean-sample` keeps the generic `RestExceptionAdviceTest`, `PageUtilTest`, and `ResultUtilTest`
- the getting-started example password now satisfies the 12-character password policy
- removed the malformed `.gitignore` entry and the empty resource file sets that made generation warn "Don't override file"
- removed hard-coded component versions from the READMEs and guides; the POMs and `docker-compose.yml` are the version sources

### Removed

- unused template APIs: `OperationLogPolicy` with the three-argument `execute`, `QueryServiceTemplate.reject`, `ResultResponseException`, `ErrorUtil.makeErrorCode`, `UseCaseOperation.findByCode`, `PasswordPolicy.checkStrength`, `AggregateRoot.removeDomainEvent`, `UserPOConverter.toPOList`, and `User.activate`
- the explicit `spring-jdbc` and `atom-common` dependencies of `start`; both still reach the executable jar through the modules

## [2.1.0] — 2026-08-08

### Changed

- made Chinese the default repository and generated-project README while retaining English as `README.en.md`
- raised the repository, CI, release workflows, and generated-project baseline from JDK 21 to JDK 25
- updated the archetype build's Maven Clean and Resources plugins and the generated project's Dependency Plugin to their latest stable releases
- added the required Lombok-MapStruct annotation-processor binding for reliable generated mappings on modern JDKs
- updated the generated Docker defaults to MySQL 26.7.0 and optional Redis 8.10.0
- updated generated projects to atom-common 1.1.0, MyBatis-Plus 3.5.17, and SpringDoc OpenAPI 3.1.0
- updated Maven JAR/source plugins and GitHub checkout actions
- aligned both Maven Enforcer rules and generated-project documentation with the bundled Maven 3.9.16 wrapper; all explicitly pinned third-party dependencies remain on their latest stable releases
- aligned Testcontainers and compatibility documentation with the generated Docker defaults
- added a protected Central Portal snapshot workflow with public resolution verification
- made release publication reject an existing Central version and verify the new artifact from a clean Maven repository

### Fixed

- include `atom-common` and Spring JDBC on the generated executable application's runtime classpath
- document that existing MySQL data volumes must follow MySQL's supported upgrade path before adopting newer generated Docker defaults
- preserve Maven, Spring, Logback, MyBatis, JSONPath, Markdown, and banner literals through Velocity filtering
- execute queries in independent read-only `REPEATABLE_READ` transactions and keep validation outside the snapshot
- expose a named `UserPageResponse` so OpenAPI clients retain the page item type
- map database lock acquisition failures to stable `CONCURRENT_OPERATION` errors and HTTP 409
- preserve already-classified operation errors at the REST boundary and provide a safe background logging policy
- compile and test a freshly generated project during the archetype integration-test lifecycle

## [2.0.0] — 2026-07-10

This is a breaking release of the generated-project architecture and public API contracts.

### Added

- Spring Boot 4.1 and Jackson 3 compatible dependencies
- secure-by-default Spring Security boundary and explicit `AuthenticatedCaller`
- mandatory `TenantId` propagation through repositories and caches
- Flyway as the only schema source, optimistic locking, and MySQL integration tests
- after-commit cache/event handling and owner-specific distributed lock handles
- `CommandServiceTemplate`, `QueryServiceTemplate`, and typed `ServiceOperation`
- AI-oriented `AGENTS.md` and `llms.txt` documentation in generated projects
- generated-project CI that compiles and tests a freshly generated reactor

### Changed

- development version moved from the 1.1 patch line to 2.0 because module, API, security, configuration, and database contracts are incompatible
- application errors use `ApplicationErrorCode`, `ApplicationException`, and `NonRetryableApplicationException`
- application ports own cache/lock contracts; technology implementations live in infrastructure modules
- the fake messaging adapter and redundant MyBatis DAO layer were removed

### Security

- removed caller-controlled role/admin headers and domain ThreadLocal identity
- trusted development headers require an explicit dev/test profile and cannot load with prod
- production datasource credentials have no local fallbacks
- internal exception details and sensitive request fields are no longer returned or logged

Migration details are in [docs/upgrade-guide.md](docs/upgrade-guide.md).

## [1.1.0] — 2025

Legacy Maven Central release based on Spring Boot 3.5. It does not contain the 2.0 architecture documented on `main`.
