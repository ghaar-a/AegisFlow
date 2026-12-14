
# ADR 0001: Initial technology stack

- **Status:** Accepted
- **Date:** 2026-11-23

## Context

AegisFlow is a portfolio-grade platform focused on software supply chain
security, built with Java backend engineering as its core specialty. The stack
must be stable, supported and compatible, favoring maturity over novelty.

## Decision

- **Java 25 (LTS).** Spring Boot 4.2.0 supports Java 17 through 27, making
  Java 25 a supported runtime.
- **Spring Boot 4.2.0 (GA).** The project uses the final general availability
  release. Milestones, release candidates and snapshots are not used.
- **Gradle with Kotlin DSL.** Type-safe build scripts.
- **Spring MVC (servlet stack)** rather than WebFlux. Persistence is blocking
  (JPA/JDBC), so a reactive stack would add complexity without benefit.
- **PostgreSQL + Flyway.** The schema is controlled exclusively by migrations;
  `ddl-auto=update` is never used.
- **Modular Monolith with Clean Architecture and Ports and Adapters.**
  Microservices are deferred until measurable technical reasons exist.
- **No Lombok.** Domain code stays explicit and framework-free.

## Consequences

- Every dependency not managed by Spring Boot (OpenAPI, ArchUnit, WireMock,
  Resilience4j) must have its compatibility with Spring Boot 4.2.0 verified
  against official documentation before adoption.
- Docker is a prerequisite for running the integration tests.
- Any change to the Spring Boot baseline requires a new ADR documenting
  the technical justification and compatibility impact.
