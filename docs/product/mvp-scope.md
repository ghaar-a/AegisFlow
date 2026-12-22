# AegisFlow — MVP Scope

- **Status:** Draft v0.1
- **Last updated:** 2026-12-21

## 1. Problem

Organizations run many applications and CI/CD pipelines. Security tools emit
reports in different formats, and nobody can consistently answer:
**can this release ship, and why?**

## 2. MVP goal

Deliver one thin, end-to-end vertical slice for a Java application:

> A pipeline sends an SBOM and a scanner report. AegisFlow evaluates them
> against a versioned policy and returns an explainable, auditable decision:
> PASS, WARN, BLOCK or INDETERMINATE.

## 3. In scope

| # | Capability | Notes |
|---|---|---|
| 1 | Human identity and access | OIDC/JWT resource server through Keycloak, with RBAC (ADMIN, SECURITY_ANALYST, DEVELOPER, AUDITOR). CI workload identity and per-application authorization are delivered by later roadmap items. |
| 2 | Portfolio | Applications, versions, artifacts |
| 3 | SBOM management | CycloneDX JSON import, validation, components, PURLs, idempotent import. Supported spec versions confirmed against the official spec in Phase 2 |
| 4 | Findings ingestion | Internal normalized model + Trivy adapter first. A second adapter follows right after the MVP slice to prove the adapter port |
| 5 | Vulnerability intelligence | CISA KEV enrichment with source and timestamp tracking. EPSS as fast-follow |
| 6 | Risk assessment | Deterministic, versioned, explainable rules |
| 7 | Policy engine | Versioned rules, four decision states |
| 8 | Release gate | Evaluate and query-decision APIs, GitHub Actions example |
| 9 | Audit trail (minimal) | Append-only record of gate decisions and policy changes |
| 10 | Quality | Unit, integration (Testcontainers), API security tests, ArchUnit, CI on pull requests |

## 4. Out of scope (planned later, not forgotten)

- CI workload identity through GitHub OIDC, including repository binding and custom audience (Roadmap 2.1).
- Per-application authorization and cross-application isolation (Roadmap 2.2 and 2.3).
- Exception management (Phase 5, right after the gate).
- Semgrep, Checkov, Gitleaks, SARIF and OSV adapters (one adapter at a time, post-MVP).
- NVD integration, dashboard UI.
- Asynchronous processing / SQS, resilience patterns beyond basic timeouts (Phase 6).
- Observability stack (Phase 7), AWS/Terraform (Phase 8), Kubernetes/GitOps (Phase 9).
- OPA and AI assistance (P2).

## 5. Use cases

| ID | Actor | Use case |
|---|---|---|
| UC-01 | Security Analyst / Admin | Register an application |
| UC-02 | CI pipeline | Register an application version and artifact |
| UC-03 | CI pipeline | Import a CycloneDX SBOM |
| UC-04 | CI pipeline | Ingest a scanner report |
| UC-05 | System (scheduled) | Refresh CISA KEV data and re-enrich findings |
| UC-06 | CI pipeline | Request a release evaluation |
| UC-07 | Developer / Analyst / Auditor | Query a decision and its explanation |
| UC-08 | Security Analyst / Admin | Create a new policy version |
| UC-09 | Analyst / Developer | Query vulnerabilities and risk per application |
| UC-10 | Auditor | Review the audit trail |

## 6. Decision semantics

| State | Meaning |
|---|---|
| PASS | Required checks completed and all criteria met |
| WARN | Issues need attention, but the policy allows proceeding |
| BLOCK | At least one mandatory rule was violated |
| INDETERMINATE | Not enough reliable information (e.g. required scanner missing, invalid report, enrichment source unavailable) |

Precedence when several outcomes apply (proposal, validated in Phase 4):
`BLOCK > INDETERMINATE > WARN > PASS`.
INDETERMINATE is never treated as PASS by any consumer, including the CI integration.

## 7. MVP acceptance scenarios

1. Clean application with all required inputs → **PASS**.
2. A critical vulnerability listed in CISA KEV → **BLOCK**, with the rule and evidence in the explanation.
3. Required scanner report missing or invalid → **INDETERMINATE**.
4. Only high-severity findings with a fix available, and the policy says warn → **WARN**.
5. The same inputs re-evaluated under the same policy version → identical decision (reproducible).
6. A decision made under policy v1 remains explainable after policy v2 is published.
7. Importing the same SBOM twice creates no duplicate or inconsistent records.
8. A malformed or oversized upload is rejected safely.
9. A request without a valid human OIDC token, with an expired token, wrong issuer or wrong API audience, is rejected.
10. A GitHub Actions workflow fails the job on BLOCK and INDETERMINATE.

## 8. Main technical risks

| Risk | Mitigation |
|---|---|
| Scope creep from the full roadmap | Vertical slice first; each phase has completion criteria |
| Large SBOMs hurting memory and DB | Streaming parse, size limits, raw documents outside PostgreSQL later (S3) |
| Historical decisions changing when external data changes | Store policy version, rule results and an enrichment snapshot per decision |
| Third-party libraries not yet compatible with Spring Boot 4.2.0 | Verify compatibility before adopting; ADR for any fallback |
| External data sources unavailable or stale | Track source and timestamp; unavailable source yields INDETERMINATE, never PASS |
| Over-engineering (premature microservices, queues, caches) | Introduce complexity only with a measured need and an ADR |
| Cloud cost (Phase 8) | Budget alerts, ephemeral demo environments |

## 9. Remaining Phase 0 deliverables

- [ ] C4 context and container diagrams
- [ ] STRIDE threat model
- [ ] Testing strategy document
- [ ] Code and commit conventions
- [ ] Product Requirements Document (expanded from this scope)

## 10. Phase 1 backlog (priority order)

| ID | Item | Done when |
|---|---|---|
| F1-01 | Module skeleton with package conventions + ArchUnit rules | Architecture tests fail on a forbidden dependency |
| F1-02 | Local environment (Docker Compose with PostgreSQL) | One command starts the dependencies |
| F1-03 | Profile-based `application.yml` + structured logging | App starts per profile, logs are JSON, no secrets in repo |
| F1-04 | Global error handling (RFC 9457 Problem Details) + validation | Error contract covered by API tests |
| F1-05 | First Flyway migration + integration test base | Migration applied in Testcontainers, schema validated |
| F1-06 | OpenAPI documentation | Swagger UI available (library compatibility verified first) |
| F1-07 | Human OIDC/JWT resource server + RBAC (Keycloak realm for local dev) | Spring Boot auto-configured decoder tests validate signature, exact issuer and API audience; timestamp validator tests cover expired and not-yet-valid tokens; role mapping and protected test-fixture authorization tests pass for all four roles; real Keycloak token integration tests execute successfully with a token from the local realm |
| F1-08 | Actuator hardening (health, probes) | Only intended endpoints exposed |
| F1-09 | GitHub Actions CI on pull requests | GitHub Actions runs `./gradlew --no-daemon clean test` on pull requests targeting `main` and pushes to `main`; a successful pull-request CI run is verified |
| F1-10 | Branch protection + PR template | An active GitHub ruleset targets `main`, requires pull requests and the successful `Build and test` status check, blocks force pushes and branch deletion for non-bypass actors; a repository PR template documents validation, security, architecture and operational review |
