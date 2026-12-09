# ADR 0003: PostgreSQL 18 and least-privilege database roles

- **Status:** Accepted
- **Date:** 2026-12-09

## Context

AegisFlow targets Amazon RDS for PostgreSQL in Phase 8, so the local database
should match a version RDS supports. Flyway needs schema-changing rights, while
the running application should not have them. Audit records must be protected
from modification even if the application is compromised.

## Decision

- **PostgreSQL 18** locally (Docker official image) and in tests. RDS supports
  version 18 with standard support until 2031.
- The Docker volume is mounted at `/var/lib/postgresql`, as required by the
  PostgreSQL 18 image layout.
- **Two roles:**
  - `aegisflow_owner` owns the database objects and is used only by Flyway.
  - `aegisflow_app` is used by the running application. It can connect and use
    the schema, and nothing else by default.
- **No default privileges.** Every migration grants the runtime role exactly the
  privileges it needs, through the Flyway placeholder `app_role`. Tables that
  must be append-only (audit) receive no UPDATE or DELETE grant.
- Credentials come from environment variables. Locally they live in the
  git-ignored `.env` file; `.env.example` documents the keys.

## Consequences

- Init scripts run only on an empty data volume; changing roles requires
  `docker compose down -v` locally. In AWS, roles are provisioned by Terraform
  (Phase 8).
- Migrations must include their grants; a table without grants is invisible
  to the application, which surfaces mistakes early.
- Tests that depend on the role split must create the roles in their own
  Testcontainers setup (planned for the first migration cycle).