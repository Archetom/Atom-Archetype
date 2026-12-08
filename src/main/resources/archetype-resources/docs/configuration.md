# Configuration reference

Runtime configuration lives in `conf/` and is packaged onto the application classpath alongside `src/main/resources/`. Test-only configuration lives in `src/test/resources/application-test.yml` and never ships inside the production jar.

## Profiles

| File | Purpose | Key behavior |
| --- | --- | --- |
| `conf/application.yml` | Shared defaults across environments | Flyway enabled, Redis disabled, trusted headers disabled, `/actuator/health` exposed |
| `conf/application-dev.yml` | Local MySQL and optional Redis | Binds to `127.0.0.1` by default; trusted headers remain off unless `ATOM_SECURITY_TRUSTED_HEADER_ENABLED=true` |
| `src/test/resources/application-test.yml` | MySQL Testcontainers integration suite | Enables trusted headers for test actors, disables Redis autoconfiguration; test classpath only |
| `conf/application-prod.yml` | Production runtime | Requires datasource environment variables, forces trusted headers off, disables OpenAPI UI by default |

Start with an explicit profile:

```bash
sh ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

Run a packaged jar in production:

```bash
SPRING_DATASOURCE_URL='jdbc:mysql://db.example:3306/app' \
SPRING_DATASOURCE_USERNAME='app_runtime' \
SPRING_DATASOURCE_PASSWORD='use-a-secret-manager' \
SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_ISSUER_URI='https://id.example.com/realms/app' \
  java -jar target/*.jar --spring.profiles.active=prod
```

Never activate `dev` and `prod` together.

## Environment variables

| Variable | Purpose |
| --- | --- |
| `SPRING_DATASOURCE_URL` | Production MySQL JDBC URL |
| `SPRING_DATASOURCE_USERNAME` | Production database username |
| `SPRING_DATASOURCE_PASSWORD` | Production database password |
| `SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_ISSUER_URI` | Trusted bearer JWT issuer URI |
| `ATOM_SECURITY_TRUSTED_HEADER_ENABLED` | Enable `X-Dev-User-Id` / `X-Dev-Tenant-Id` in `dev` or `test` only |
| `SERVER_ADDRESS` | Override `dev` bind address (defaults to `127.0.0.1`) |
| `ATOM_REDIS_ENABLED` | Enable `RedisCacheStore` (`false` by default) |
| `SPRING_DATA_REDIS_HOST` / `PORT` / `PASSWORD` | Redis connection settings when enabled |
| `SPRINGDOC_API_DOCS_ENABLED` / `SPRINGDOC_SWAGGER_UI_ENABLED` | Opt-in OpenAPI exposure in `prod` |

## Authentication and tenancy

### Production authentication

Whenever a `JwtDecoder` bean is configured (via `issuer-uri`, `jwk-set-uri`, or `public-key-location`), `SecurityConfig` authenticates bearer JWTs and `ActorJwtAuthenticationConverter` maps verified claims to `ActorPrincipal`:

| Property | Default | Description |
| --- | --- | --- |
| `atom.security.jwt.user-id-claim` | `sub` | Positive numeric actor ID |
| `atom.security.jwt.tenant-claim` | `tenant_id` | Positive numeric tenant ID |
| `atom.security.jwt.authorities-claim` | `scope` | Space-separated string or array of granted authorities |

Tokens missing a positive actor or tenant ID are rejected with HTTP 401. Without a `JwtDecoder` and without the dev/test trusted-header adapter, every `/api/**` request fails closed with HTTP 401.

### Guarded development headers

`TrustedHeaderAuthenticationFilter` is registered only under `@Profile("(dev | test) & !prod")` when `atom.security.trusted-header.enabled=true`. Both `X-Dev-User-Id` and `X-Dev-Tenant-Id` must be positive integers; authorities come exclusively from server configuration (`atom.security.trusted-header.authorities`), never from client headers.

## Flyway, JDBC, and Redis

- **Flyway**: Migrations live in `src/main/resources/db/migration/V<N>__*.sql`. `spring.sql.init.mode=never` ensures Flyway is the single schema source.
- **Spring `JdbcClient`**: Persistence adapters use `TenantJdbcSupport` (`platform.persistence`) for explicit parameterized SQL, generated-key extraction, and `version` optimistic-lock checks.
- **Redis**: Disabled by default (`NoOpCacheStore`). Every `CacheStore` key is prefixed with `tenant:<tenantId>:<namespace>:<key>`.
- **Notifications**: `LoggingUserNotificationAdapter` in `features.user.adapter` is active under `@Profile("!prod")`; `UserEventHandler` resolves `UserNotificationPort` optionally via `ObjectProvider` and logs a debug notice if no production adapter is supplied.

## Logging and async propagation

`conf/logback-spring.xml` writes structured console and rolling file logs (`./logs/app`) carrying `%X{requestId:-}`. `RequestIdFilter` reuses valid `[A-Za-z0-9._-]{1,64}` `X-Request-Id` headers and replaces malformed values; `AsyncTaskConfig` propagates MDC context across `@Async` handlers.
