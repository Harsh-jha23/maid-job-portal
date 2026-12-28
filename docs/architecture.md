# Architecture

## System shape

The application is a modular monolith: one Spring Boot deployment, organized
into cohesive backend modules, with explicit controller, service, and
repository responsibilities.

```text
Browser
  | same-origin HTML/CSS/JavaScript
  | relative REST calls: /api/v1/...
  v
Caddy
  | serves frontend/ files
  | reverse proxies /api/* only
  v
Spring Boot REST API
  Controller -> Service -> Repository
                         |
                         v
                  MySQL 8 database
```

Caddy and the backend are planned deployment components; this diagram describes
the target architecture, not a currently running system.

## Frontend and API boundary

- Static HTML, CSS, and vanilla JavaScript live in `frontend/`.
- The frontend calls versioned REST endpoints using relative URLs, for example
  `fetch("/api/v1/jobs")`.
- Frontend code must not contain a hardcoded production API hostname.
- Caddy serves frontend assets and routes `/api/*` to Spring Boot. This gives
  the browser one public origin and avoids a separate production API origin.
- API controllers accept and return DTOs. Persistence entities are not exposed
  as the public API contract.

## Backend responsibilities

The planned backend is organized around business capabilities such as
authentication, users/profiles, jobs, applications, and administration. Exact
module boundaries will be refined as those features are implemented.

Within a module:

1. **Controller** maps HTTP requests to application operations and handles
   transport-level concerns.
2. **Service** enforces business rules and coordinates work.
3. **Repository** performs persistence operations through Spring Data JPA.
4. **DTO and validation** define and validate the API input/output contract.

Cross-cutting concerns such as error responses and security configuration will
be centralized rather than reimplemented in each feature.

## Authentication and authorization

- Authentication uses Spring Security with server-side sessions.
- Passwords are stored as BCrypt hashes, never as plaintext.
- CSRF protection is required for state-changing session-authenticated requests.
- Authorization is based on the `WORKER`, `EMPLOYER`, and `ADMIN` roles, with
  ownership checks enforced by backend business logic where appropriate.
- Production cookies use `HttpOnly`, `Secure`, and `SameSite` settings.
- Phone OTP delivery is behind a provider abstraction so application logic is
  not coupled to a specific SMS vendor.

Security behavior must be tested at the backend boundary; hiding a UI control
does not authorize an operation.

## Persistence and migrations

- MySQL 8 is the sole relational database target.
- Spring Data JPA and Hibernate map backend persistence models to relational
  data.
- Flyway migrations define and evolve the database schema in version control.
- Application startup and test setup must use the appropriate environment
  configuration; production secrets must be supplied outside the repository.

Flyway is the source of truth for schema evolution. Tests should verify
migrations against MySQL-compatible infrastructure, with Testcontainers planned
for integration tests.

## Configuration and environments

Development, test, and production configuration remain distinct. Environment-
specific values and secrets are supplied by the relevant runtime environment,
not embedded in frontend assets or committed configuration. `.env` files and
credential material are excluded from Git.

## Testing strategy

- Unit tests use JUnit 5 and Mockito for service-level business rules.
- API and persistence integration tests exercise Spring components and database
  behavior; Testcontainers is the planned approach for real MySQL integration
  coverage.
- Frontend behavior will be validated with browser/manual checks appropriate to
  the implemented feature; no frontend framework or package toolchain is
  currently selected.
- CI will run the repository's automated checks after the corresponding
  application and workflow phases are implemented.

## Deployment shape

The planned production topology uses Docker Compose, Caddy, Spring Boot, and
MySQL on Oracle Cloud. Caddy is the public entry point; the API and database
should not require separate public browser origins. Deployment implementation
and operational hardening belong to a later roadmap phase.
