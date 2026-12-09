# ADR 0002: Enforce module boundaries and layering with ArchUnit

- **Status:** Accepted
- **Date:** 2026-11-23

## Context

AegisFlow is a modular monolith with Clean Architecture. Boundaries that exist
only as convention erode silently. The architecture must fail the build when
it is violated.

## Decision

Architecture rules are executable tests using the plain `com.tngtech.archunit:archunit`
library (version 1.4.2, which supports Java 25), written as regular JUnit tests.
The `archunit-junit5` engine is not used because its compatibility with the
JUnit generation shipped by Spring Boot 4 was not verified.

Rules:

1. `domain` must not depend on Spring, Jakarta, Hibernate or JSON libraries.
2. `domain` must not depend on `application` or `adapter`.
3. `application` must not depend on `adapter`, persistence or web frameworks.
4. `adapter.in` must not depend on `adapter.out`.
5. A module may only be used by others through its `api` package.
6. Modules may only depend on the modules allowed in the dependency matrix
   (see `ArchitectureTest`); `identity` and `audit` are usable by every module.
7. No dependency cycles between modules.

The rules are parameterized and tested against valid and intentionally invalid
fixtures, so an ineffective rule cannot pass unnoticed.

## Consequences

- `api` packages must be self-contained and must not expose `domain` types.
- Changing the allowed dependency matrix requires editing `ArchitectureTest`
  and this ADR in the same pull request.
- Rules pass vacuously until module code exists; the fixture tests guarantee
  the rules themselves are effective.