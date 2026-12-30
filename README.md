# Domestic Worker Job Portal

A web portal for domestic workers to find employment opportunities and for
employers to hire domestic workers.

## Project status

The repository contains a static frontend and Spring Boot backend. The browser
uses same-origin `/api/v1/` REST routes, server-side sessions, and CSRF tokens;
production page code does not load the development fixture modules. The backend
uses MySQL and Flyway for registration, profiles, jobs, applications, saved
jobs, identity verification, reporting, moderation, and administrative audit.

## Fixed technology stack

- **Frontend:** HTML5, CSS3, and vanilla JavaScript
- **Backend:** Java 21, Spring Boot 4.2.1, Spring Security, and Maven
- **API:** REST
- **Database:** MySQL 8.4, Spring Data JPA, and Hibernate
- **Migrations:** Flyway
- **Testing:** JUnit 5, Mockito, and Testcontainers
- **Deployment:** Oracle Cloud, Docker, Docker Compose, and Caddy
- **CI/CD and source control:** GitHub Actions, Git, and GitHub

The backend will be a modular monolith. The frontend will remain a separate
static application and will communicate with the backend only through REST.
React, Angular, Vue, PostgreSQL, and a separately exposed production API
hostname are out of scope.

## Features

- Separate worker and employer registration, sign-in, profiles, and account
  security.
- Phone OTP verification through a development provider or configured SMS
  provider.
- Job creation, moderation, search, saved listings, and application lifecycle
  management.
- Private identity-verification evidence with worker/employer review workflows.
- Reports, administrative dashboards, account controls, and audit history.
- Same-origin frontend/API routing, server-side sessions, CSRF protection, and
  role- and ownership-based authorization.

## Architecture

```mermaid
flowchart LR
    Browser -->|HTTPS / same origin| Caddy
    Caddy -->|static files| Frontend["HTML, CSS, vanilla JS"]
    Caddy -->|/api/*| Backend["Spring Boot REST API"]
    Backend -->|JPA + Flyway| MySQL["MySQL 8.4"]
    Backend --> Evidence["Private evidence volume"]
```

In production, MySQL is the private OCI HeatWave database, not a Compose
container. See [system architecture](docs/system-architecture.md) and
[deployment architecture](docs/deployment.md).

## Repository layout

```text
backend/       Spring Boot modular monolith and MySQL migrations
docker-compose.yml       Local MySQL, backend, and same-origin Caddy entry point
docker-compose.prod.yml  Caddy and backend connected to OCI HeatWave
docs/          Architecture and delivery roadmap
frontend/      Static HTML, CSS, and vanilla JavaScript
```

## Environment configuration

- For local development, copy `.env.example` to `.env` and set unique local
  database passwords and `OTP_PEPPER`. The filled `.env` is ignored by Git.
- The checked-in `.env.example` and `.env.prod.example` are templates with
  placeholders only; never commit populated environment files, credentials, or
  private user data.
- Production configuration belongs on the server. Follow
  [deploy/README.md](deploy/README.md); do not put production DB/SMS/OCI
  credentials in GitHub Actions.

## Local database setup

The local Compose stack starts MySQL 8.4 on a private Docker network with a
persistent named volume. Spring Boot waits for MySQL health, then Flyway applies
the versioned migrations in `backend/src/main/resources/db/migration/`.
Configure `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`, and `MYSQL_ROOT_PASSWORD` in
the ignored local `.env` before starting the stack. No MySQL port is published
to the host.

See [database design](docs/database-design.md) for the schema and migration
overview.

## Production request flow

The local Compose stack uses one public origin. Caddy serves the files in
`frontend/` and reverse proxies `/api/*` to Spring Boot. Browser JavaScript
uses only relative paths such as `/api/v1/jobs`.

## Run and verify locally

Install Docker Desktop, then start the complete stack from the repository root:

```powershell
Copy-Item .env.example .env
# Edit .env and set unique local DB_PASSWORD, MYSQL_ROOT_PASSWORD, and OTP_PEPPER values.
# To enable the local admin bootstrap, also set ADMIN_BOOTSTRAP_ENABLED=true,
# ADMIN_BOOTSTRAP_PHONE, and a unique ADMIN_BOOTSTRAP_PASSWORD.
docker compose -f docker-compose.yml up --build -d
```

Open `http://localhost:8080` and `http://localhost:8080/api/v1/health`. The
local-only Compose setup binds to loopback,
uses the `dev` profile, and exposes development OTPs in challenge responses.
Do not expose this profile or these endpoints to untrusted networks. Admin
bootstrap is disabled unless explicitly enabled with credentials in `.env`.
The default Spring profile is `prod`; starting without an explicit profile
requires production database, OTP pepper, SMS provider, and HTTPS configuration.

If port 8080 is already in use, set a different loopback host port before
starting Compose (the application remains on container port 80):

```powershell
$env:LOCAL_HTTP_PORT = "8082"
docker compose -f docker-compose.yml up --build -d
```

The API and application logs can be inspected with
`docker compose -f docker-compose.yml logs -f backend`.
Stop containers with `docker compose -f docker-compose.yml stop`; named database,
evidence, and Caddy volumes remain in place.

## Docker usage

The local stack is defined in `docker-compose.yml`; use the commands in
[Run and verify locally](#run-and-verify-locally). To validate Compose settings
without starting containers:

```powershell
docker compose -f docker-compose.yml config --quiet
```

The production stack is intentionally separate and contains only Caddy and the
backend. It requires server-side configuration and OCI networking; see
[deployment](#deployment) before using it.

## API documentation

The API is rooted at `/api/v1/` and is documented in
[docs/api-specification.md](docs/api-specification.md). The machine-readable
OpenAPI document is `backend/src/main/resources/openapi.yaml`. Local health
check: `http://localhost:8080/api/v1/health`.

## Testing

Run backend verification from the repository root:

```powershell
mvn -f backend/pom.xml verify
```

Integration tests use Testcontainers and require a working Docker environment.
The CI workflow also checks frontend JavaScript syntax, builds ARM64 container
images, and scans them for vulnerabilities. See [docs/test-report.md](docs/test-report.md)
for the latest recorded coverage and known test limitations.

## Screenshots

No reviewed screenshots are currently checked in. Add approved, synthetic-data
screenshots under `docs/screenshots/` and link them here when available; do not
include real phone numbers, addresses, identity evidence, or account details.

## Deployment

Production deployment is manual and gated; documentation does not imply that
cloud infrastructure is provisioned. Follow [deploy/README.md](deploy/README.md)
and [docs/deployment-guide.md](docs/deployment-guide.md). OCI Always Free eligibility,
capacity, private database access, server-only credentials, backup setup, and
public HTTPS must be verified by an authorized operator before deployment.
Use [docs/release-checklist.md](docs/release-checklist.md) for image-digest
eligibility and pre-launch acceptance gates.

Suggested real-API smoke workflow:

1. Register an employer and worker, verify each OTP, and sign in.
2. Save each account's profile from its profile page.
3. As the employer, create a job and publish it from **Manage jobs**.
4. As the worker, search by city/category, open the live listing, save it, and
   apply; inspect the application in **Applications**.
5. As the employer, review the applicant and update its status.
6. As the administrator, review live dashboard counts, verification requests,
   reports, and job moderation queues.

See [deploy/README.md](deploy/README.md) for the OCI Always Free Console steps,
private HeatWave TLS/network setup, DuckDNS, CI/CD approval, encrypted backups,
rollback, and production acceptance checklist. [docs/deployment.md](docs/deployment.md)
covers the local Compose stack. The local HTTP entry point deliberately uses a
non-Secure session cookie for localhost; production uses HTTPS and Secure cookies.
Production operations are documented in
[backup policy](docs/backup-policy.md), [restore procedure](docs/restore-procedure.md),
[monitoring](docs/monitoring.md), [incident response](docs/incident-response.md),
and [production maintenance](docs/production-maintenance.md). Database, SMS,
OCI storage, and notification credentials remain server-side.

## Security and configuration principles

- Use server-side sessions, BCrypt password hashes, CSRF protection, and
  role-based authorization for `WORKER`, `EMPLOYER`, and `ADMIN`.
- Production session cookies must be `HttpOnly`, `Secure`, and `SameSite=Lax`.
- Phone OTP delivery uses a provider abstraction; production provider credentials
  belong only in the server's protected environment, never in source control or
  GitHub Actions.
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
