# Domestic Worker Job Portal

A web portal for domestic workers to find employment opportunities and for
employers to hire domestic workers.

## Project status

The repository currently contains foundation and requirements/architecture
documentation. The frontend, backend, database, deployment configuration, and
automated tests have not been implemented yet.

## Fixed technology stack

- **Frontend:** HTML5, CSS3, and vanilla JavaScript
- **Backend:** Java 21, Spring Boot, Spring Security, and Maven
- **API:** REST
- **Database:** MySQL 8, Spring Data JPA, and Hibernate
- **Migrations:** Flyway
- **Testing:** JUnit 5, Mockito, and Testcontainers
- **Deployment:** Oracle Cloud, Docker, Docker Compose, and Caddy
- **CI/CD and source control:** GitHub Actions, Git, and GitHub

The backend will be a modular monolith. The frontend will remain a separate
static application and will communicate with the backend only through REST.
React, Angular, Vue, PostgreSQL, and a separately exposed production API
hostname are out of scope.

## Repository layout

```text
backend/       Spring Boot modular monolith (planned)
deploy/        Docker Compose and Caddy configuration (planned)
docs/          Architecture and delivery roadmap
frontend/      Static HTML, CSS, and vanilla JavaScript (planned)
```

## Production request flow

Production will use one public origin. Caddy will serve the files in
`frontend/` and reverse proxy `/api/*` requests to the Spring Boot application.
Browser code will use relative paths such as `/api/v1/jobs`, so it does not
need an API hostname configured in JavaScript.

## Security and configuration principles

- Use server-side sessions, BCrypt password hashes, CSRF protection, and
  role-based authorization for `WORKER`, `EMPLOYER`, and `ADMIN`.
- Production session cookies must be `HttpOnly`, `Secure`, and `SameSite`.
- Phone OTP delivery will depend on a provider abstraction; provider credentials
  belong in deployment secrets, never in source control.
- Keep development, test, and production configuration separate.
- Validate user input in both the browser and the backend. Backend validation
  remains authoritative.
- Do not commit credentials, tokens, OTP provider secrets, or `.env` files.

## Delivery

Start with [docs/requirements.md](docs/requirements.md), then see
[docs/system-architecture.md](docs/system-architecture.md),
[docs/database-design.md](docs/database-design.md),
[docs/api-specification.md](docs/api-specification.md),
[docs/user-workflows.md](docs/user-workflows.md), and
[docs/security-design.md](docs/security-design.md). The active phase plan is in
[docs/development-roadmap.md](docs/development-roadmap.md). Work proceeds one
phase at a time; completing a phase does not automatically start the next one.
