# AegisFlow — Roadmap (v0.2)

- **Status:** Draft, pending owner approval
- **Last updated:** 2026-12-09
- **Supersedes:** the phase list in the original master prompt, where they overlap.

Origin IDs (e.g. 2.4) refer to the improvement proposal reviewed on 2026-12-09.
Estimates are expressed in cycles, not weeks, and will be recalibrated after Phase 1.

## Principles

1. No rewrite: module names and the api/domain/application/adapter layout stay.
2. One change per pull request; an ADR when a decision changes.
3. Security before features: ingestion, authorization and audit come before advanced risk.
4. Every item ends in a test, a CI rule or an artifact.
5. One tool per function: no redundant scanners.
6. Missing information never becomes PASS.

## Foundation and CI (Phase 1)

| Origin | Item | Priority | Acceptance |
|---|---|---|---|
| 1.1 | ArchUnit rules | P0 | Build fails on a forbidden dependency |
| 1.2 | `ddl-auto=validate`, `open-in-view=false` | P0 | Schema changes only through Flyway; test proves it |
| new | Two database roles: schema owner (Flyway) and runtime | P0 | Runtime role cannot alter the schema |
| 1.3 | CI: build and tests, then one SAST and one SCA tool, Dependabot | P0/P1 | Pull request blocked on failing build; critical findings fail the check |
| 1.4 | Actuator exposes only health and info publicly | P0 | Access-denied test for other endpoints |
| 1.5 | No secrets in repository; secret scanning and push protection | P0 | Scanning enabled; test config has no credentials |

## Identity and authorization

| Origin | Item | Priority | Lands in | Acceptance |
|---|---|---|---|---|
| F1-07 | Human users via OIDC (Keycloak), RBAC | P0 | Phase 1 | Authn/authz tests for four roles |
| 2.2, 2.3 | Per-application scoping and negative tests | P0 | Phase 2 (first Application endpoint) | Principal of app A gets 403/404 on app B |
| 2.1 | CI authenticates with GitHub OIDC; bound to `repository_id`, custom `aud` | P0 | ADR in cycle 5, implemented with Release Gate (Phase 5) | Token from another repository rejected |
| 2.4 | Immutable audit via database privileges | P1 | When audit lands | Testcontainers test: UPDATE/DELETE denied for runtime role |

## Ingestion

| Origin | Item | Priority | Acceptance |
|---|---|---|---|
| 3.1 | Size, time and JSON depth limits | P0 | Oversized and deeply nested inputs rejected |
| 3.2 | JSON only in MVP; XML explicitly rejected | P0 | XML upload returns a controlled error |
| 3.3 | Schema validation: CycloneDX first, SARIF with its adapter | P0 | Invalid documents rejected with safe errors |
| 3.4 | UNIQUE (content hash, application version) | P0 | Concurrent duplicate imports yield one record |
| 3.5 | Pending or failed import yields INDETERMINATE | P0 | Evaluation test |
| 3.6 | Real Trivy and SARIF corpora generated in CI | P1 | Adapters parse them; fuzzing is P2 |

## Risk and policy

| Origin | Item | Priority | Acceptance |
|---|---|---|---|
| 4.1 | CISA KEV (P0), EPSS (P1) in EnrichmentSnapshot with source, date, hash; last valid snapshot within a per-environment TTL, then INDETERMINATE | P0/P1 | Source-outage tests |
| 4.2 | Each rule result records factor and value | P0 | Decision explains itself |
| 4.4 | Waivers: owner, justification, expiry, audit | P1 | Expired waiver stops applying |
| 4.5 | Observation mode: decision recorded with `enforced=false` | P1 | Would-be BLOCK stays visible |
| 4.6 | Determinism tests (tool to be verified against JUnit 6) | P1 | Same inputs, same decision, in any order |
| 4.3 | VEX | P2 | After RBAC, audit and provenance exist |

## Own supply chain

| Item | Priority | Notes |
|---|---|---|
| CycloneDX SBOM of AegisFlow on every build | P1 | Dogfooding |
| Provenance and signing with `actions/attest` (cosign for images in Phase 8) | P1 | Do not claim a SLSA level without evidence |
| JDK patching through `setup-java` and Gradle toolchain | P1 | CI builds with the latest 25.x |
| Gradle dependency verification | P1 | When the dependency set stabilizes |
| Spring Modulith spike on `audit` | P2 | ADR in Phase 6; avoid two sources of boundary truth |

## Removed

- SPDX support (outside scope).
- Post-quantum follow-up (no verifiable acceptance criterion).