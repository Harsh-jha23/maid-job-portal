# Delivery roadmap

Build and verify one phase at a time. A phase is complete only after its scope
has been reviewed and its applicable checks have been run. Do not begin the
next phase automatically.

## Phase 0 — Repository foundation

- Record the fixed stack, architecture boundaries, security expectations, and
  phased delivery plan.
- Establish repository layout and basic Git/editor hygiene.
- No application functionality.

## Phase 1 — Backend and frontend skeleton

- Create the Java 21/Maven Spring Boot application and modular package
  boundaries.
- Establish the separate static `frontend/` application and initial REST
  conventions.
- Keep configuration profiles separate for development, tests, and production.
- Verify the backend builds and the initial automated test setup runs.

## Phase 2 — Persistence foundation

- Add MySQL 8 connectivity, Spring Data JPA/Hibernate, and Flyway migrations.
- Define initial account/role data structures and persistence conventions.
- Verify migrations and persistence integration tests against MySQL-compatible
  test infrastructure.

## Phase 3 — Authentication and account access

- Implement registration/login and server-side session authentication.
- Add BCrypt password hashing, CSRF protection, role-based authorization, and
  phone OTP behind a provider abstraction.
- Verify positive and negative authorization, session, and validation cases.

## Phase 4 — Worker and employer job workflows

- Implement worker and employer profiles, job publishing/search, and
  applications according to agreed product rules.
- Add validated REST DTOs, service rules, persistence, and feature tests.
- Connect vanilla JavaScript pages to relative `/api/v1/...` endpoints.

## Phase 5 — Administration and production hardening

- Implement the agreed admin workflows and audit-sensitive checks.
- Review input validation, error handling, authorization boundaries, and
  operational behavior.
- Add coverage for important edge cases and security-sensitive flows.

## Phase 6 — Container deployment and CI/CD

- Add Docker images/Compose configuration and Caddy routing for one public
  origin.
- Configure GitHub Actions checks and document Oracle Cloud deployment
  operations.
- Verify the deployment path in an appropriate environment before describing it
  as working.

## Phase completion notes

At each phase boundary, document:

- What was added and why.
- How requests, application logic, and persistence interact for the phase.
- Which tests or checks were actually run and their results.
- Known gaps that remain before the next phase.

Git commits should mark completed milestones. Never include secrets, local
environment files, or credentials in a commit.
