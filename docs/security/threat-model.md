# AegisFlow — Threat Model (STRIDE)

- **Status:** Draft v0.1, to be reviewed at the end of every phase
- **Last updated:** 2026-12-09
- **Scope:** the AegisFlow application, its database and its integrations.
  This is a design-level analysis, not evidence of compliance with any standard.

## 1. Assets

| Asset | Why it matters |
|---|---|
| Release decisions and their explanations | Gate software delivery; a wrong PASS is the worst outcome |
| Policies and their versions | Define what is allowed |
| Audit trail | Evidence of who did what |
| SBOMs and scanner reports | Reveal internal components and weaknesses |
| Enrichment snapshots | Basis for risk decisions |
| Credentials and tokens | Grant access to all of the above |

## 2. Data flows and trust boundaries

```mermaid
flowchart LR
    subgraph untrusted["Untrusted"]
        user["Human client"]
        ci["CI runner"]
        feeds["External feeds<br/>OSV, KEV, EPSS"]
    end
    subgraph idp["Identity providers"]
        kc["Keycloak"]
        gh["GitHub OIDC"]
    end
    subgraph trusted["AegisFlow trust zone"]
        api["API and modules"]
        db[("PostgreSQL")]
    end

    user -->|"1 authenticated requests"| api
    ci -->|"2 uploads and evaluation requests"| api
    feeds -->|"3 enrichment data"| api
    api -->|"4 token validation"| kc
    api -->|"4 token validation"| gh
    api -->|"5 SQL"| db
```

Boundaries: (1) and (2) cross from untrusted clients into the API; (3) brings external data
in; (5) is internal and protected by network rules and database roles.

## 3. STRIDE analysis

Status values: **planned** (with the roadmap item that delivers it) or **built**.
Every mitigation must end in a test or a CI rule before the item is considered done.

| ID | STRIDE | Threat | Mitigation | Status | Verified by |
|---|---|---|---|---|---|
| T-01 | Spoofing | Stolen or replayed human token | Short-lived JWTs from the identity provider, issuer and audience validation, MFA at the provider | planned: F1-07 | Auth tests: expired, wrong issuer, wrong audience |
| T-02 | Spoofing | A workflow from another repository impersonates an application's CI | Validate `iss`, custom `aud`, `repository_id`, `ref`; bind each application to an immutable repository ID | planned: roadmap 2.1 | Token from another repository is rejected |
| T-03 | Spoofing | Token meant for another service accepted (audience confusion) | Mandatory audience check per issuer | planned: roadmap 2.1 | Test with foreign audience |
| T-04 | Tampering | Forged or altered SBOM or report claims a clean result | Bind uploads to application version and artifact digest; content hash; schema validation; mark unverifiable inputs INDETERMINATE | planned: Phase 2, 3 | Mismatched digest yields INDETERMINATE |
| T-05 | Tampering | SQL injection | Parameterized JPA queries only; no string-built native queries | built (convention) | Code review rule, security tests |
| T-06 | Tampering | Decisions or audit records altered after the fact | Append-only tables; runtime role has no UPDATE or DELETE on audit data | planned: roadmap 2.4 | Testcontainers test: UPDATE denied |
| T-07 | Tampering | Poisoned or intercepted enrichment data | TLS, source and timestamp recorded, snapshot hash, sanity checks, INDETERMINATE on anomalies | planned: Phase 3, 4 | WireMock tests with malformed feeds |
| T-08 | Repudiation | A user denies approving a policy or exception | Audit event with authenticated actor, resource, result and correlation ID | planned: roadmap 2.4 | Audit test per sensitive action |
| T-09 | Repudiation | A pipeline claims AegisFlow approved a release | Decisions retrievable by ID; later, signed decision attestations | planned: Phase 5 (attestation P2) | Decision lookup test |
| T-10 | Information disclosure | A principal reads another application's data (BOLA) | Per-application authorization on every query and use case | planned: roadmap 2.2, 2.3 | Application A gets 403 or 404 on B |
| T-11 | Information disclosure | Stack traces or internals in error responses | RFC 9457 Problem Details with sanitized messages; no stack traces in prod | planned: F1-04 | Error contract tests |
| T-12 | Information disclosure | Secrets or tokens in logs and traces | Logging rules, no token or secret logging, redaction tests | planned: Phase 1 and 7 | Log capture test |
| T-13 | Information disclosure | SBOM contents leak internal package names | Scoped access, encryption at rest, private storage | planned: Phase 2, 8 | Authorization tests, infrastructure scan |
| T-14 | Information disclosure | Actuator endpoints expose internals | Expose only health and info; authenticated by default | planned: F1-08 | Access-denied tests |
| T-15 | Denial of service | Oversized, deeply nested or compressed uploads | Size, time and depth limits; streaming parse; reject archives | planned: roadmap 3.1 | Oversized and nested input tests |
| T-16 | Denial of service | Unbounded queries or pagination | Mandatory pagination with a maximum page size; indexes for use cases | planned: Phase 2 | Pagination tests |
| T-17 | Denial of service | External feed outage or slowness stalls evaluations | Timeouts, cached snapshot within TTL, then INDETERMINATE; circuit breaker later | planned: Phase 4, 6 | Failure-injection tests |
| T-18 | Denial of service | Request flooding by a client or a leaked CI token | Rate limiting per principal | planned: Phase 6 | Rate-limit tests |
| T-19 | Denial of service | Parser resource exhaustion (regex, JSON) | Parser limits, no unbounded regex on input | planned: Phase 2 | Adversarial corpus tests |
| T-20 | Elevation of privilege | A DEVELOPER performs analyst or admin actions | RBAC enforced at endpoints and in use cases | planned: F1-07 | Role matrix tests |
| T-21 | Elevation of privilege | XXE or unsafe deserialization via uploads | JSON only in the MVP, XML rejected, no Java deserialization | planned: roadmap 3.2 | XML and serialized-object rejection tests |
| T-22 | Elevation of privilege | Uploaded content executed by the server | Uploads are data only; never executed or interpreted as code | built (design rule) | Architecture review, upload tests |
| T-23 | Elevation of privilege | Unauthorized policy change makes everything PASS | Only authorized roles edit policies; versioned and audited; changes require review | planned: Phase 4 | Authorization and audit tests |
| T-24 | Elevation of privilege | Exception abuse (self-approval, no expiry) | Approver differs from requester; mandatory expiry and justification | planned: roadmap 4.4 | Exception workflow tests |
| T-25 | Tampering | Malicious dependency in AegisFlow's own build | Dependency scanning, lockfiles, SBOM, provenance attestation | planned: roadmap 1.3, supply chain | CI checks |
| T-26 | Elevation of privilege | Compromised third-party GitHub Action | Pin actions to full commit SHAs, minimal workflow permissions, OIDC instead of long-lived keys | planned: roadmap 1.3 | CI review, workflow linter |
| T-27 | Tampering | A pipeline ignores the decision and releases anyway | Make the AegisFlow check a required status in branch protection; deploy only attested artifacts | planned: Phase 5, 10 | Documented control, demo pipeline |

## 4. Residual risks and limits

- AegisFlow reports and gates; it cannot force an external pipeline to obey (T-27).
  Enforcement depends on repository and deployment controls.
- A compromised identity provider defeats authentication; mitigated only by provider hardening.
- Feeds can be wrong or late; the design makes staleness visible, not impossible.

## 5. Review

Re-run this analysis when a new integration, role or data flow is added, and at the
end of each roadmap phase. New threats get an ID and an owner.