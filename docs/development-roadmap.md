# Development roadmap

Deliver one phase at a time. Review the phase diff, run applicable checks, and
record known gaps before considering the next phase. Do not start a later phase
without a new user prompt.

## Phase 0 — Repository foundation (complete)

- Establish repository directories and Git/editor conventions.
- Record fixed stack and initial system boundaries.
- No application functionality.

## Phase 1 — Requirements and architecture (complete)

- Define worker, employer, and admin requirements and identify open product
  policies.
- Design the modular monolith, same-origin REST path, access model, workflows,
  normalized MySQL data model, and API inventory.
- Review privacy/security decisions before schema or application code is built.
- Validate documentation consistency; no application tests or runtime behavior
  exist in this phase.

## Phase 2 — Backend and frontend skeleton

- Create the Java 21 Maven Spring Boot application and modular package
  boundaries.
- Establish the static HTML/CSS/vanilla JavaScript frontend and relative API
  calling convention.
- Separate development, test, and production configuration.
- Verify backend build, application startup, baseline tests, and API error
  conventions.

## Phase 3 — Persistence foundation

- Add MySQL 8, Spring Data JPA/Hibernate, and Flyway.
- Implement the agreed schema incrementally through migrations.
- Verify schema constraints and migration upgrades with MySQL-compatible
  Testcontainers tests.

## Phase 4 — Identity, sessions, and OTP

- Implement role-aware worker/employer registration and login, adult-worker
  validation, BCrypt, server-side sessions, CSRF, and account status.
- Add OTP provider abstraction, one-time challenges, rate limits, and test
  provider.
- Verify authentication, OTP abuse cases, authorization, and session behavior.

## Phase 5 — Profiles and job marketplace

- Implement worker/employer profiles, categories, preferences, job creation,
  public-safe search, saved jobs, and applications.
- Enforce private-address separation, job/application state rules, role and
  ownership checks.
- Add service, API, and database integration tests plus browser checks.

## Phase 6 — Verification and trust/safety

- Implement consent-based identity requests, private document storage, admin
  review, reporting, moderation, suspension, and audit records.
- Define and verify document access, retention, and admin controls before
  handling real documents.
- Test unauthorized access, decisions, reports, and audit behavior.

## Phase 7 — Admin operations and production hardening

- Add account management and privacy-conscious aggregate statistics.
- Complete security review, accessibility/usability checks, operational logging,
  backups, monitoring, and incident procedures.
- Resolve all launch-blocking policy questions listed in the design docs.

## Phase 8 — Containers, CI/CD, and Oracle Cloud deployment

- Add Docker/Compose deployment and Caddy serving frontend assets while
  reverse-proxying `/api/*` to Spring Boot through one public origin.
- Add GitHub Actions checks and document Oracle Cloud operations/secrets.
- Verify deployment, TLS, migrations, backup/restore, and health behavior in an
  appropriate environment before claiming production readiness.

## Phase exit checklist

- Scope and modified files reviewed; Git diff has no accidental changes.
- Applicable automated tests/checks actually run and their results recorded.
- Security/privacy-sensitive behavior tested at the backend boundary.
- Documentation updated with decisions, remaining gaps, and operational notes.
- Milestone committed without secrets, tokens, credentials, or `.env` files.

## Decisions that may change sequencing

Third-party identity verification, OTP provider contracts, address disclosure,
and applicable jurisdictional obligations may affect phases and must be
resolved before implementing those integrations or collecting real documents.
