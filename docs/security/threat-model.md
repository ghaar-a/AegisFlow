
# AegisFlow — Threat Model (STRIDE)

- **Status:** Draft v0.1, to be reviewed at the end of every phase
- **Last updated:** 2026-12-23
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
    api -->|"4 token validation / JWKS retrieval"| kc
    api -->|"4 token validation"| gh
    api -->|"5 SQL"| db
```

Boundaries: (1) and (2) cross from untrusted clients into the API; (3) brings external data
in; (4) represents trust in external identity providers and their signing keys; (5) is
internal and protected by network rules and database roles.

## 3. STRIDE analysis

Status values: **planned** (with the roadmap item that delivers it), **built**, or
**partially built** when the implemented control does not yet cover the complete
threat scenario. Every mitigation must end in a test or a CI rule before the item
is considered done.

| ID | STRIDE | Threat | Mitigation | Status | Verified by |
|---|---|---|---|---|---|
| T-01 | Spoofing | Stolen, expired or forged human token | Short-lived Keycloak JWTs, signature verification through JWKS, exact issuer and API audience validation, timestamp validation. MFA is not currently enforced by the local realm. | partially built: F1-07; MFA remains outstanding | Spring Boot auto-configured decoder tests using local JWKS for signature, issuer and audience; timestamp validator tests; real Keycloak integration tests using a fresh realm token, including successful ADMIN authentication and rejection of a tampered signature and missing token. |
| T-02 | Spoofing | A workflow from another repository impersonates an application's CI | Validate `iss`, custom `aud`, `repository_id`, `ref`; bind each application to an immutable repository ID | planned: roadmap 2.1 | Token from another repository is rejected |
| T-03 | Spoofing | A workload token meant for another service or repository is accepted | Validate the workload issuer and custom audience, then bind the token to the expected immutable repository ID; human API audience is independently enforced by F1-07 | planned: roadmap 2.1 | Workload token with foreign audience or repository ID is rejected |
| T-04 | Tampering | Forged or altered SBOM or report claims a clean result | Bind uploads to application version and artifact digest; content hash; schema validation; mark unverifiable inputs INDETERMINATE | planned: Phase 2, 3 | Mismatched digest yields INDETERMINATE |
| T-05 | Tampering | SQL injection | Parameterized JPA queries only; no string-built native queries | built (convention) | Code review rule, security tests |
| T-06 | Tampering | Decisions or audit records altered after the fact | Append-only tables; runtime role has no UPDATE or DELETE on audit data | planned: roadmap 2.4 | Testcontainers test: UPDATE denied |
| T-07 | Tampering | Poisoned or intercepted enrichment data | TLS, source and timestamp recorded, snapshot hash, sanity checks, INDETERMINATE on anomalies | planned: Phase 3, 4 | Controlled HTTP-stub tests to be selected and adopted for malformed feeds |
| T-08 | Repudiation | A user denies approving a policy or exception | Audit event with authenticated actor, resource, result and correlation ID | planned: roadmap 2.4 | Audit test per sensitive action |
| T-09 | Repudiation | A pipeline claims AegisFlow approved a release | Decisions retrievable by ID; later, signed decision attestations | planned: Phase 5 (attestation P2) | Decision lookup test |
| T-10 | Information disclosure | A principal reads another application's data (BOLA) | Per-application authorization on every query and use case | planned: roadmap 2.2, 2.3 | Application A gets 403 or 404 on B |
| T-11 | Information disclosure | Stack traces or internals in error responses | RFC 9457 Problem Details with sanitized messages; no stack traces in prod | built: F1-04 | `SecurityProblemHandlerTest` verifies sanitized 401/403 Problem Details responses, headers and absence of exception details; global error contract tests |
| T-12 | Information disclosure | Secrets or tokens in logs and traces | Logging rules, no token or secret logging, redaction tests | planned: Phase 1 and 7 | Log capture test |
| T-13 | Information disclosure | SBOM contents leak internal package names | Scoped access, encryption at rest, private storage | planned: Phase 2, 8 | Authorization tests, infrastructure scan |
| T-14 | Information disclosure | Actuator endpoints expose internals | Expose only health and info; restrict public access to exact GET paths; hide health component details | built: F1-08 | `ActuatorSecurityIntegrationTest` verifies public health/probes/info, hidden health components, authentication requirements and 404 responses for non-exposed endpoints. |
| T-15 | Denial of service | Oversized, deeply nested or compressed uploads | Size, time and depth limits; streaming parse; reject archives | planned: roadmap 3.1 | Oversized and nested input tests |
| T-16 | Denial of service | Unbounded queries or pagination | Mandatory pagination with a maximum page size; indexes for use cases | planned: Phase 2 | Pagination tests |
| T-17 | Denial of service | External feed outage or slowness stalls evaluations | Timeouts, cached snapshot within TTL, then INDETERMINATE; circuit breaker later | planned: Phase 4, 6 | Failure-injection tests |
| T-18 | Denial of service | Request flooding by a client or a leaked CI token | Rate limiting per principal | planned: Phase 6 | Rate-limit tests |
| T-19 | Denial of service | Parser resource exhaustion (regex, JSON) | Parser limits, no unbounded regex on input | planned: Phase 2 | Adversarial corpus tests |
| T-20 | Elevation of privilege | A DEVELOPER performs analyst or admin actions | RBAC enforced at endpoints and in use cases | partially built: F1-07 | Role-to-authority mapping and role matrix against test-only fixture endpoints. This does not yet prove permissions on production business endpoints. |
| T-21 | Elevation of privilege | XXE or unsafe deserialization via uploads | JSON only in the MVP, XML rejected, no Java deserialization | planned: roadmap 3.2 | XML and serialized-object rejection tests |
| T-22 | Elevation of privilege | Uploaded content executed by the server | Uploads are data only; never executed or interpreted as code | built (design rule) | Architecture review, upload tests |
| T-23 | Elevation of privilege | Unauthorized policy change makes everything PASS | Only authorized roles edit policies; versioned and audited; changes require review | planned: Phase 4 | Authorization and audit tests |
| T-24 | Elevation of privilege | Exception abuse (self-approval, no expiry) | Approver differs from requester; mandatory expiry and justification | planned: roadmap 4.4 | Exception workflow tests |
| T-25 | Tampering | Malicious dependency in AegisFlow's own build | GitHub Dependency Review blocks introduced critical vulnerabilities; Gradle dependency graph and Dependabot alerts/security updates improve visibility and remediation; SBOM and provenance remain planned | partially built: roadmap 1.3 | Verify submitted graph, Dependency Review results, Dependabot alerts and required gate |
| T-26 | Elevation of privilege | Compromised third-party GitHub Action | Full-SHA action pins, least-privilege workflow permissions and Dependabot action updates; OIDC for future external credentials remains planned | partially built: roadmap 1.3; workload OIDC remains roadmap 2.1 | Audit workflow refs, permissions, CI runs and ruleset configuration |
| T-27 | Tampering | A pipeline ignores the decision and releases anyway | Make the AegisFlow check a required status in branch protection; deploy only attested artifacts | planned: Phase 5, 10 | Documented control, demo pipeline |

## 4. Residual risks and limits

- AegisFlow reports and gates; it cannot force an external pipeline to obey (T-27).
  Enforcement depends on repository and deployment controls.
- A compromised identity provider defeats authentication; mitigated only by provider hardening.
- The local Keycloak realm does not currently enforce MFA. The resource server's JWT
  validation does not, by itself, provide a second authentication factor.
- The real Keycloak integration tests establish successful interoperability with the
  configured local realm for the tested scenarios: issuer, API audience, signature
  validation through JWKS, ADMIN authentication and rejection of tampered or missing
  tokens. They do not establish MFA enforcement or test every possible token failure.
- The local JWKS integration tests independently verify the Spring Boot decoder's
  signature, issuer and audience validation against a controlled signing key.
- The current role matrix uses test-only fixture endpoints. It does not establish
  final authorization rules for business operations or per-application isolation.
- Feeds can be wrong or late; the design makes staleness visible, not impossible.

## 5. Review

Re-run this analysis when a new integration, role or data flow is added, and at the
end of each roadmap phase. New threats get an ID and an owner.
