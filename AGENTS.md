# AGENTS.md — liquibase-ddm-ext

Custom Liquibase extension for the EPAM Digital Data Platform. Adds DDM (Digital Data Model) change types and SQL generators targeting PostgreSQL with Citus distribution support. Pure Java library — no Spring Boot runtime.

## Build Commands

```bash
mvn test                    # run all 363 tests
mvn package                 # build JAR (also runs Javadoc + SBOM)
mvn package -DskipTests     # build without tests
mvn compile                 # compile only
```

Tests are fast (<5 s total) — always run them after any change.

## Architecture

Each DDM operation has three parts wired by Liquibase SPI (registered in `META-INF/services/`):

1. **Change** (`change/core/Ddm*Change.java`) — parses the changelog XML, validates, and produces a `SqlStatement`
2. **Statement** (`statement/core/Ddm*Statement.java`) — plain DTO carrying parameters
3. **SqlGenerator** (`sqlgenerator/core/Ddm*Generator.java`) — converts Statement → SQL string

When adding a new operation, create all three and register both Change and SqlGenerator in their respective SPI files.

## Project Structure

- `src/main/java/.../extension/change/core/` — 34 Liquibase `Change` implementations
- `src/main/java/.../extension/sqlgenerator/core/` — 15 `SqlGenerator` implementations
- `src/main/java/.../extension/statement/core/` — 15 `SqlStatement` DTOs
- `src/main/resources/META-INF/services/` — Java SPI registrations for Change and SqlGenerator
- `src/main/resources/parameters.xml` — history-table column definitions

## Key Files

| File | Purpose |
|---|---|
| `pom.xml` | Build config, all dependency versions as properties |
| `src/main/resources/parameters.xml` | History-table column schema |
| `src/main/resources/META-INF/services/liquibase.change.Change` | SPI registration for all Change classes |
| `src/main/resources/META-INF/services/liquibase.sqlgenerator.SqlGenerator` | SPI registration for all SqlGenerator classes |
| `src/test/java/.../DdmTest.java` | Shared test helper — parses XML changelogs against MockDatabase |

## Key Dependencies

| Artifact | Version |
|---|---|
| `org.liquibase:liquibase-core` | 5.0.2 |
| `com.fasterxml.jackson.core:jackson-databind` | 2.21.4 |
| `org.junit.jupiter:junit-jupiter-*` | 6.0.3 |
| `org.mockito:mockito-core` | 5.23.0 |

## Version Alignment

Keep `junit-jupiter.version` and `mockito.version` in sync with what the platform's Spring Boot BOM manages. The current platform uses Spring Boot 4.1.x. To find target values, check `spring-boot-dependencies-<version>.pom` on Maven Central.

## Code Style

- No comments unless the WHY is non-obvious
- Tests mirror the main package structure one-to-one
- XML changelog fixtures for tests live in `src/test/resources/*.xml`
- Tests use JUnit Jupiter 6 (`org.junit.jupiter.api`) and Mockito 5

## Testing Conventions

- `DdmTest` is the shared test helper — parses XML changelog fixtures and runs them against `MockDatabase`
- One test class per source class, mirroring the package structure
- Always run `mvn test` after any change to verify all 363 tests pass

## What to Avoid

- Do not add Spring Boot starters or `@SpringBootApplication` — this is a library, not an application
- Do not change `liquibase.version` (5.0.2) without testing against the actual Liquibase API surface — many internal APIs are used directly
- Do not upgrade `jackson-databind` past 2.x without updating all import paths (Jackson 3 uses the `tools.jackson` groupId with different package names)
