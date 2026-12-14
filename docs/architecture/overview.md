
# AegisFlow — Architecture Overview

- **Status:** Draft v0.1
- **Last updated:** 2026-12-10

## 1. Style

Modular Monolith with Clean Architecture and Ports and Adapters.
One deployable unit, explicit module boundaries, evolvable later.

## 2. Modules

| Module | Responsibility | Owns |
|---|---|---|
| `identity` | Authentication context, roles, per-application CI authorization | Role model, principal abstraction |
| `portfolio` | Application inventory and component inventory | Application, ApplicationVersion, Artifact, Component, ComponentRelation |
| `ingestion` | Upload, validation and parsing of SBOMs and scanner reports | ImportRecord (hash, status), SBOM parser, scanner adapters |
| `vulnerability` | Normalized vulnerabilities, findings, external intelligence | Vulnerability, Finding, EnrichmentSnapshot |
| `risk` | Deterministic, explainable risk assessment | RiskRuleSet (versioned), RiskAssessment |
| `policy` | Versioned policies and decision logic | Policy, PolicyVersion, PolicyDecision |
| `release` | Orchestrates an evaluation and persists its outcome | ReleaseEvaluation |
| `audit` | Append-only audit trail | AuditEvent |

## 3. Dependency rules

```mermaid
flowchart LR
    release --> policy
    release --> portfolio
    policy --> risk
    risk --> vulnerability
    risk --> portfolio
    vulnerability --> portfolio
    ingestion --> portfolio
    ingestion --> vulnerability
```

Additional rules:

1. Modules interact only through another module's `api` package. Everything else is internal.
2. No cyclic dependencies between modules.
3. `audit` exposes a recording contract that all modules may call; `audit` depends on no business module.
4. `identity` is cross-cutting: modules receive the caller identity through an abstraction, never through framework classes in the domain.
5. A `domain` package must not depend on Spring, Spring Data, JPA/Hibernate, web or third-party tool classes.
6. External tool formats (Trivy, SARIF, ...) never leak beyond their adapter.
7. Application-wide HTTP concerns that do not belong to a specific business module are implemented as inbound adapters under `com.aegisflow.adapter.in.web`. These adapters must not access module internals directly.

## 4. Package convention

Application-wide inbound adapters:

```text
com.aegisflow
└── adapter/
    └── in/
        └── web/
            └── error/       global HTTP exception handling
```

Business modules:

```text
com.aegisflow.<module>
├── api/            public contracts (interfaces and records) for other modules
├── domain/         entities, value objects, domain services (framework-free)
├── application/    use cases and outbound ports
└── adapter/
    ├── in/web/             REST controllers and request/response models
    └── out/
        ├── persistence/    JPA entities, repositories, mappers
        └── <tool>/         external integrations (e.g. trivy, kev)
```

Domain objects and JPA entities are separate classes. The mapping cost is
accepted to keep domain logic testable without a database.

## 5. Initial domain model

```mermaid
erDiagram
    APPLICATION ||--o{ APPLICATION_VERSION : has
    APPLICATION_VERSION ||--o{ ARTIFACT : produces
    APPLICATION_VERSION ||--o| SBOM_SNAPSHOT : "described by"
    SBOM_SNAPSHOT ||--o{ COMPONENT : contains
    COMPONENT ||--o{ COMPONENT_RELATION : "depends on"
    APPLICATION_VERSION ||--o{ IMPORT_RECORD : receives
    IMPORT_RECORD ||--o{ FINDING : yields
    VULNERABILITY ||--o{ FINDING : "referenced by"
    FINDING }o--o| COMPONENT : "affects"
    VULNERABILITY ||--o{ ENRICHMENT_SNAPSHOT : "enriched by"
    APPLICATION_VERSION ||--o{ RELEASE_EVALUATION : evaluated
    RELEASE_EVALUATION }o--|| POLICY_VERSION : "evaluated under"
    POLICY ||--o{ POLICY_VERSION : versions
    RELEASE_EVALUATION ||--o{ RULE_RESULT : explains
```

Key principles:

- **Findings are append-only facts.** Reprocessing the same report must not create duplicates (idempotency via content hash).
- **A decision is a snapshot.** A `RELEASE_EVALUATION` records the policy version, per-rule results (`RULE_RESULT`) and the enrichment data used, so it stays reproducible after policies or external data change.
- **Missing information is explicit.** Absence of required data produces INDETERMINATE, never PASS.

## 6. Release gate flow

```mermaid
sequenceDiagram
    participant CI as GitHub Actions
    participant REL as release
    participant ING as ingestion
    participant RSK as risk
    participant POL as policy
    participant AUD as audit

    CI->>ING: Upload SBOM and scanner report
    ING-->>CI: Accepted (validated, idempotent)
    CI->>REL: Request evaluation (application version)
    REL->>RSK: Assess risk
    RSK-->>REL: Risk assessment with factors
    REL->>POL: Evaluate under active policy version
    POL-->>REL: PASS / WARN / BLOCK / INDETERMINATE + rule results
    REL->>AUD: Record decision
    REL-->>CI: Decision and explanation
    Note over CI: Job fails on BLOCK and INDETERMINATE
```

## 7. Enforcement

Architecture rules above are verified automatically with ArchUnit (backlog item F1-01).
Convention alone is not considered sufficient.
