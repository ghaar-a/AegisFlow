
# AegisFlow — Engineering Conventions

- **Status:** Draft v0.1
- **Last updated:** 2026-12-23

## Git workflow

- Trunk-based: `main` is always releasable; work happens in short-lived branches
  named `<type>/<short-description>` (for example `feat/sbom-import`).
- Changes are submitted through pull requests; direct pushes to `main` are
  blocked by the active GitHub `protect-main` ruleset.
- The `protect-main` ruleset targets `main`, requires a pull request and the
  successful `Build and test` status check, and blocks force pushes and branch
  deletion for actors without bypass permission.
- Repository administrators are explicitly included in the ruleset bypass list.
  Administrative bypass is an intentional exception and must not be interpreted
  as enforcement against repository administrators.
- Pull requests use `.github/pull_request_template.md` to record change type,
  validation, security review, architecture and compatibility, documentation,
  and operational impact.
- Commits follow Conventional Commits in English: `feat`, `fix`, `docs`, `test`,
  `refactor`, `build`, `ci`, `chore`, `perf`. Optional scope is the module name
  (`feat(portfolio): ...`). Subject in the imperative, at most 72 characters.
- A commit closes a validated, coherent cycle; it is not made per edit.
- Every GitHub Actions reference declared with `uses:` must be pinned to
  its full 40-character commit SHA and retain a comment identifying the
  corresponding release version. Dependabot must track GitHub Actions updates.
- Versioning is SemVer; `0.x` until the MVP is complete. Releases are tags `vX.Y.Z`.
- A decision that changes architecture or technology gets an ADR in `docs/adr/`.

## Java

- Java 25 features are welcome where they simplify code: records, sealed types,
  pattern matching.
- No Lombok. Constructor injection only. Domain objects are immutable where practical.
- Time comes from an injected `Clock`; never call `Instant.now()` in domain code.
- Module layout and dependency rules are enforced by ArchUnit (ADR 0002).
- Domain exceptions are unchecked and carry a stable error code; they are translated
  to HTTP at the adapter boundary only.
- Logging uses SLF4J with parameterized messages. Never log secrets, tokens,
  credentials or full request bodies.

## HTTP API

- Base path `/api/v1`; breaking changes create `/api/v2`.
- Errors use RFC 9457 Problem Details with a stable `type` per error kind and no
  internal details.
- Error responses use the `application/problem+json` media type.
- The `type` URI is an absolute, stable identifier. The `instance` identifies the
  request path.
- The `title` is a short, stable summary. The `detail` is safe for external clients
  and must never expose exception messages, stack traces, SQL, internal paths,
  credentials or implementation details.
- Validation errors may include an `errors` extension containing `field` and
  `message`. Rejected values and request bodies must never be included.

### Standard problem types

| Error kind | HTTP status | Type |
|---|---:|---|
| Validation error | 400 | `urn:aegisflow:problem:validation-error` |
| Malformed request | 400 | `urn:aegisflow:problem:malformed-request` |
| Resource not found | 404 | `urn:aegisflow:problem:resource-not-found` |
| Unexpected internal error | 500 | `urn:aegisflow:problem:internal-error` |

Other Spring MVC HTTP errors use a stable type in the form
`urn:aegisflow:problem:http-{status}` and a sanitized generic detail.

Authentication and authorization failures produced by the security filter chain
are handled by the security configuration and are covered by F1-07.

- Collections are always paginated: default size 20, maximum 100.
- Timestamps are ISO 8601 in UTC.
- Every endpoint documents its required role in the OpenAPI description.

## Database

- The application schema is `aegisflow`. The `public` schema is reserved for
  Flyway metadata and administrative objects.
- Schema changes are managed exclusively by Flyway migrations named
  `V<number>__<description>.sql`, stored in `src/main/resources/db/migration`.
- A migration that has been applied to a shared environment is immutable.
  Corrections are delivered through a new forward migration.
- Flyway connects using the schema-owner role. The application connects using
  the runtime role. These credentials must remain separate.
- The schema owner owns application database objects and executes migrations.
  The runtime role must not own application objects and must not have permission
  to create, alter or drop schemas, tables, sequences or other database objects.
- The runtime role receives only the privileges required by each migration,
  through the Flyway `app_role` placeholder. No broad default privileges are
  granted.
- Tables and columns use `snake_case`. Table names are singular
  (for example, `audit_event`).
- Constraints have explicit names with the prefixes `pk_`, `uk_`, `fk_` and
  `ck_`.
- Timestamps use PostgreSQL `timestamptz`.
- Primary keys use PostgreSQL `uuid`, generated by the database with
  `uuidv7()` by default. PostgreSQL 18 provides UUIDv7 generation natively;
  no UUID extension is required.
- Hibernate uses `ddl-auto: validate` and `hibernate.default_schema: aegisflow`.
  Hibernate validates the schema; it never creates or updates database objects.
- The Flyway schema-history table is maintained separately from application
  tables. The runtime role must not receive access to migration metadata.
- Append-only tables, especially audit records, must not grant UPDATE or DELETE
  to the runtime role.

## Configuration and secrets

- No secret, token or credential in the repository, tests or logs.
- Local configuration lives in the git-ignored `.env`; `.env.example` lists the keys.
- Profiles: none (tests), `dev`, `prod`.
- The `dev` and `prod` profiles include the `database` profile group.
- The datasource uses the runtime role; Flyway uses the schema-owner role.
- Testcontainers integration tests use isolated PostgreSQL 18 instances and
  must not depend on local `.env` credentials or a developer database.

## Definition of done

As defined in the master project prompt, section 11, plus: tests written with the
feature, documentation updated, threat model reviewed when a new flow or role appears.
