# AegisFlow

**Secure Software Supply Chain & Cloud Security Platform**

AegisFlow centralizes software supply chain security. It ingests results from
existing security tools (SBOMs, SCA, SAST, IaC, secrets and container scans),
normalizes and correlates them, prioritizes risk with an explainable
deterministic engine, and gates releases through versioned, auditable policies.

> **Status:** early development (Phase 1 — project foundation).
> Nothing here is production-ready yet.

## Tech stack (current)

| Area | Choice |
|---|---|
| Language | Java 25 (LTS) |
| Framework | Spring Boot 4.2.0 |
| Build | Gradle (Kotlin DSL) |
| Database | PostgreSQL 18 + Flyway |
| Security | Spring Security, OAuth2 Resource Server (OIDC) |
| Tests | JUnit, Testcontainers, ArchUnit |

Architecture: Modular Monolith, Clean Architecture, Ports and Adapters.

## Documentation

- [MVP scope](docs/product/mvp-scope.md)
- [Roadmap](docs/product/roadmap.md)
- [Architecture overview](docs/architecture/overview.md)
- [C4 diagrams](docs/architecture/c4.md)
- [Threat model (STRIDE)](docs/security/threat-model.md)
- [Testing strategy](docs/engineering/testing-strategy.md)
- [Engineering conventions](docs/engineering/conventions.md)
- Architecture decisions: [ADR 0001](docs/adr/0001-initial-technology-stack.md),
  [ADR 0002](docs/adr/0002-enforce-architecture-with-archunit.md),
  [ADR 0003](docs/adr/0003-postgresql-18-and-least-privilege-roles.md)

## Prerequisites

- JDK 25
- Docker with Compose v2

## Build and test

```bash
./gradlew build
```

Tests start their own PostgreSQL through Testcontainers; no local setup is needed.

## Run locally

```bash
cp .env.example .env
# Replace every "replace-me-*" value; generate each one with: openssl rand -hex 24
docker compose up -d
SPRING_PROFILES_ACTIVE=dev ./gradlew bootRun
```

- `.env` is git-ignored. Never commit it.
- The database listens on `127.0.0.1:5432` only.
- Roles are created on the first start of an empty volume. To start from scratch:
  `docker compose down -v`.
- Until authentication is configured (Phase 1, F1-07), every HTTP endpoint,
  including `/actuator/health`, answers `401`. This is expected.

## Profiles

| Profile | Logs | Configuration |
|---|---|---|
| (none) | plain text | used by tests (Testcontainers supplies the database) |
| `dev` | plain text | database settings read from `.env` |
| `prod` | structured JSON (ECS) | database settings from environment variables |

## Roadmap

See [docs/product/roadmap.md](docs/product/roadmap.md).