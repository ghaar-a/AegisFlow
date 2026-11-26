# ADR 0001: Initial technology stack

- **Status:** Accepted
- **Date:** 2026-11-23

## Context

AegisFlow is a portfolio-grade platform focused on software supply chain
security, built with Java backend engineering as its core specialty. The stack
must be stable, supported and compatible, favoring maturity over novelty.

## Decision

- **Java 25 (LTS).** Spring Boot 4 keeps a Java 17 baseline, so Java 25 is supported.
- **Spring Boot 4.2.0 (general availability).** The 4.1.x line was considered
  the more conservative option, but 4.2.0 was a final release when the project
  started and the initial build passed. Pre-release versions (milestones, RCs,
  snapshots) are never used.
- **Gradle with Kotlin DSL.** Type-safe build scripts.
- **Spring MVC (servlet stack)** rather than WebFlux. Persistence is blocking
  (JPA/JDBC), so a reactive stack would add complexity without benefit.
- **PostgreSQL + Flyway.** The schema is controlled exclusively by migrations;
  `ddl-auto=update` is never used.
- **Modular Monolith with Clean Architecture and Ports and Adapters.**
  Microservices are deferred until measurable technical reasons exist.
- **No Lombok.** Domain code stays explicit and framework-free.

## Consequences

- Every dependency not managed by Spring Boot (OpenAPI, ArchUnit, WireMock, Resilience4j) must have its compatibility with Spring Boot 4.2 verified
  against official documentation before adoption.
- Docker is a prerequisite for running the integration tests.
- Falling back to 4.1.x remains possible if a critical dependency is not compatible; such a change requires a new ADR.