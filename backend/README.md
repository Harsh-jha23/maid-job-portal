# Saathi backend

Java 21 Maven application using Spring Boot 4.2.1, Spring MVC, Spring Security,
Spring Data JPA/Hibernate, MySQL 8, Flyway, Jakarta Validation, and Actuator.
The backend implements account registration, OTP verification, session
authentication, password management, account suspension/revocation, and the
worker/employer profile management and identity-verification review APIs.
It also implements job posting/search, application submission/withdrawal,
employer decisions, status audit history, and saved jobs. Admin APIs provide
live dashboard counts, worker/employer search and account history, private
verification review, complaint/report intake, job moderation, and append-only
administrative audit history.

## Run locally----

Requirements: JDK 21 and Maven 3.9+ (Spring Boot supports Maven 3.6.3+).

1. Copy `.env.example` to `.env` and set unique local database credentials,
   `MYSQL_ROOT_PASSWORD`, and an OTP pepper of at least 32 bytes. No passwords
   or peppers are preconfigured.
2. Start MySQL:

   ```powershell
   docker compose -f compose.mysql.yaml up -d
   ```

3. Set the environment values in the current shell or load `.env`, then start:

   ```powershell
   $env:SPRING_PROFILES_ACTIVE = "dev"
    $env:DB_NAME = "saathi"
    $env:DB_USERNAME = "saathi_dev"
    $env:DB_PASSWORD = "your-local-password"
    $env:OTP_PEPPER = "your-unique-random-secret-at-least-32-bytes"
    mvn spring-boot:run
   ```

Flyway applies `src/main/resources/db/migration` on startup. Verify
`http://localhost:8080/api/v1/health` and `http://localhost:8080/actuator/health`.
The development-only OpenAPI YAML is at
`http://localhost:8080/api-docs/openapi.yaml`.

## Profiles and database policy

- `dev`: local development OTP responses and OpenAPI enabled; never expose this
  profile on a public or untrusted network.
- `test`: database connection comes from the MySQL Testcontainers suite;
  OpenAPI enabled for contract tests.
- `prod`: requires `DB_HOST`, `DB_NAME`, `DB_USERNAME`, and `DB_PASSWORD`;
  secure/HttpOnly/SameSite session cookies, an HTTPS SMS adapter configuration,
  an OTP hashing secret, and OpenAPI disabled.

All profiles use `spring.jpa.hibernate.ddl-auto=validate`. Flyway is the only
schema-creation or schema-change mechanism. SQL initialization is disabled.
Production credentials must be injected through a secrets manager or the
deployment environment; never put them in the repository.

## API and security baseline

- Versioned routes start at `/api/v1/`.
- `/api/v1/health` is a minimal process check. `/actuator/health` includes the
  configured database health indicator and never reveals component details.
- Session-backed CSRF uses `GET /api/v1/auth/csrf` and the `X-CSRF-TOKEN`
  header. Login, logout, password changes, and recovery rotate/clear CSRF state.
- Public job reads and health checks are permitted; worker, employer, and admin
  route prefixes require their matching role.
- Job search returns only active, non-expired postings from active employers.
  Employer writes are owner-scoped; publication rechecks employer account
  status. Expiry is derived from indexed `expires_at`; reopening renews the
  30-day listing window.
- Search accepts `city`, `locality`, `postalCode`, repeated `category`, salary
  bounds, `paymentFrequency`, daily-hours bounds, benefit booleans,
  `sort=NEWEST|RELEVANCE`, `page`, and `size` (maximum 50). MySQL applies the
  filters and pagination before results reach the browser.
- Exact residential addresses and employer contact fields are never joined
  into public job responses. Applicant views are limited to owned jobs and do
  not return worker phone numbers.
- Worker and employer profile endpoints are owner-scoped. Employer-facing
  worker projections and worker-facing employer projections are separate safe
  DTOs; exact employer residential addresses are omitted outside owner/admin
  profile-review routes.
- Phone OTP verification is separate from identity verification. Identity
  requests require explicit consent and move through `PENDING`, `VERIFIED`, or
  `REJECTED`; only admins can review or decide.
- Verification evidence accepts PDF/JPEG/PNG up to 5 MB and worker photos accept
  JPEG/PNG up to 2 MB. `PrivateEvidenceStorage` keeps objects outside static
  content, and private evidence links are reason-recorded, single-use, and
  expire after two minutes. Configure `EVIDENCE_STORAGE_DIRECTORY` to a
  dedicated private volume, not the frontend/web root. The local adapter uses
  owner-only POSIX permissions or filesystem ACLs. Production deployments
  should provide a private encrypted storage adapter with equivalent access
  controls, backup, malware scanning, and a retention/deletion policy.
- User records store a BCrypt password hash, normalized phone, status, role,
  and phone-verification state. Admin search masks phone numbers in DTOs.
- Public registration is limited to worker/employer routes and consumes a
  purpose-bound, short-lived, single-use phone-verification grant. There is no
  admin registration endpoint.
- OTPs are random, purpose-bound HMAC hashes at rest, expire after five minutes,
  have a resend cooldown and attempt limits, and are not logged. The `dev`
  provider keeps codes in process memory and returns them only in dev responses.
- Password changes and recovery update a credential version. Existing sessions
  are rejected on the next request; admin suspension also revokes sessions.
- OpenAPI is a static 3.1 YAML contract served only in `dev` and `test`; there
  is no Swagger UI or documentation endpoint in `prod`.

## Layer responsibilities

| Layer | Responsibility |
|---|---|
| `controller` | HTTP boundary, `/api/v1/` routing, query parameters, and DTO input/output. Controllers do not contain persistence rules. |
| `service` | Transaction boundaries, account/profile rules, role checks, normalization, and orchestration. |
| `repository` | Spring Data JPA persistence interfaces and focused database queries. |
| `entity` | Hibernate mappings for accounts, worker/employer profiles, profile attributes, and verification records. |
| `dto` | Validated request objects and safe response/error shapes; entities are never serialized as API output. |
| `config` | Cross-cutting Spring configuration, including the security filter chain and password hashing. |
| `security` | Database-backed `UserDetails` principal and active-account/role authorities. |
| `exception` | Domain exceptions, request IDs, JSON error creation, and global exception handling. |
| `validation` | Reusable Jakarta constraints for phone numbers and worker age. |
| `mapper` | Explicit conversion between persistence entities and public DTOs. |

`src/test` contains security primitive tests and MySQL 8.4 Testcontainers
integration tests for OTP/registration, login/logout, password recovery/change,
CSRF, cross-role denial, profile updates/privacy, private evidence access,
session revocation, job ownership/publication, location/salary search,
migrations, health, and OpenAPI.

## Production setup

The production SMS implementation is a configurable JSON-over-HTTPS adapter;
the vendor-specific request shape must be matched to the chosen provider. Set
`SMS_PROVIDER_URL`, `SMS_PROVIDER_API_KEY`, and `SMS_SENDER_ID` through a secrets
manager. Also set `OTP_PEPPER` to a randomly generated secret with at least 32
bytes. Never enable development OTP exposure in production.

For first-admin bootstrap, use a protected deployment operation: inject
`ADMIN_BOOTSTRAP_ENABLED=true`, `ADMIN_BOOTSTRAP_PHONE`, and a unique,
high-entropy `ADMIN_BOOTSTRAP_PASSWORD` into a one-off production startup.
The bootstrap fails if any admin already exists. Immediately disable the flag
and remove the bootstrap secrets, then sign in and rotate the password. There
are no built-in/default production administrator credentials.
