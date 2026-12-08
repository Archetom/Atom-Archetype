# Getting started

Atom Archetype `3.0.0-SNAPSHOT` (`main` branch) generates **Agent-Native Java 27 + Spring Boot 4.2 single-module vertical-slice DDD applications**. (For the previous 11-module `2.3.0` Maven Central release, see the [upgrade guide](upgrade-guide.md).)

## Prerequisites

- JDK 27
- Maven 3.10.0+ (or the repository's bundled `./mvnw`)
- Docker and Docker Compose v2 (for local MySQL and Testcontainers integration tests)

## Generate and build a 3.0 project from source

From the archetype repository root:

```bash
CI=false make demo
cd target/generated-projects/atom-demo
CI=false sh ./mvnw test
```

Or generate with custom coordinates after `CI=false ./mvnw clean install -Dgpg.skip=true`:

```bash
./mvnw -B org.apache.maven.plugins:maven-archetype-plugin:3.4.1:generate \
  -DarchetypeGroupId=io.github.archetom \
  -DarchetypeArtifactId=atom-archetype \
  -DarchetypeVersion=3.0.0-SNAPSHOT \
  -DgroupId=com.example.orders \
  -DartifactId=orders-service \
  -Dpackage=com.example.orders \
  -Dversion=1.0.0-SNAPSHOT
```

## Run locally with MySQL

```bash
cd orders-service
docker compose up -d mysql

ATOM_SECURITY_TRUSTED_HEADER_ENABLED=true \
  sh ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

Flyway automatically applies migrations from `src/main/resources/db/migration/` on startup.

Create a sample user with guarded development headers:

```bash
curl -i -X POST http://localhost:8080/api/v1/users \
  -H 'Content-Type: application/json' \
  -H 'X-Dev-User-Id: 1001' \
  -H 'X-Dev-Tenant-Id: 42' \
  -d '{
    "username": "alice_01",
    "email": "alice@example.com",
    "password": "Password123",
    "realName": "Alice"
  }'
```

## Verification and sample removal

```bash
make agent-check SCOPE=fast      # Unit tests + self-healing ArchitectureBoundaryTest
make agent-check SCOPE=full      # Full gate including MySQL Testcontainers
make clean-sample                # Removes features.user slice while keeping platform.* and Agent Skills
```

See [Architecture](architecture.md) and the generated [configuration guide](../src/main/resources/archetype-resources/docs/configuration.md) for production JWT setup.
