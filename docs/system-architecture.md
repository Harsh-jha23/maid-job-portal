# System architecture

## Architecture goals

- Deliver a domestic-worker marketplace with separate worker, employer, and
  administrator capabilities.
- Keep the backend a modular monolith: one deployable Spring Boot application,
  with business capabilities separated by module.
- Keep the frontend as static HTML, CSS, and vanilla JavaScript in `frontend/`.
- Use REST and a single public production origin. Frontend requests use
  relative `/api/v1/...` paths.
- Protect personal information, verification documents, account access, and
  moderation actions by default.

## System context

```mermaid
flowchart LR
    W[Worker browser]
    E[Employer browser]
    A[Admin browser]
    C[Caddy: HTTPS, static files, API reverse proxy]
    F[Static frontend<br/>HTML, CSS, vanilla JS]
    API[Spring Boot REST API<br/>modular monolith]
    DB[(MySQL 8)]
    OTP[OTP provider adapter]
    OBJ[Private document object storage]

    W -->|same public origin| C
    E -->|same public origin| C
    A -->|same public origin| C
    C -->|static paths| F
    C -->|/api/*| API
    API -->|JPA repositories| DB
    API -->|send OTP only| OTP
    API -->|private, authorized document operations| OBJ
```

The OTP provider and private object storage are integration boundaries, not
selected vendors. Credentials are runtime secrets. The diagram describes the
target system; the repository does not yet contain a running application or
deployment.

## Production and request path

1. A browser loads static pages from Caddy.
2. Frontend JavaScript calls relative URLs such as `GET /api/v1/jobs`.
3. Caddy reverse proxies `/api/*` to the Spring Boot application while keeping
   the browser on the same origin.
4. Spring Security checks the session, CSRF token where required, role, and
   resource ownership.
5. The controller validates the request DTO and delegates to a service.
6. The service applies business rules and calls repositories; repositories use
   JPA/Hibernate to read or change MySQL data.
7. DTOs, not persistence entities, form the API contract.

The API and database do not need separate public browser origins. CORS should
not be used as a substitute for authentication, CSRF protection, or
authorization.

## Backend modular monolith

Suggested capability modules:

| Module | Responsibility |
|---|---|
| `identity` | Accounts, roles, registration, login/session, OTP challenges, and account status. |
| `worker` | Worker profile, experience, skills/categories, preferences, and saved jobs. |
| `employer` | Employer profile and private residential information. |
| `jobs` | Job creation, publication, search, expiry, and moderation state. |
| `applications` | Apply, applicant visibility, and application state transitions. |
| `verification` | Consent, verification requests, private document metadata, and decisions. |
| `trust` | Reports, abuse review, suspension workflows, and moderation case handling. |
| `administration` | Admin-only account operations, platform statistics, and audit records. |
| `shared` | API error format, validation conventions, clock/time utilities, and cross-cutting infrastructure only. |

Each capability owns its business rules and persistence access. A module should
not bypass another module's service by directly changing its tables. Keep
transactions within a business operation. Avoid splitting modules into
microservices until there is demonstrated operational need.

The jobs module needs a scheduled expiry process to mark due postings as
`EXPIRED`. Search and application services must also check `expires_at` against
the current time, so a delayed scheduler cannot leave an expired job open for
new applications.

Within a module, use:

```text
REST controller -> application service -> repository -> MySQL
       |                 |
 request/response DTO    business and authorization rules
```

Controllers handle HTTP translation and request validation. Services enforce
business policy and ownership. Repositories handle persistence. Global
exception handling converts expected failures into stable API error responses
without exposing stack traces or sensitive fields.

## Main data ownership

- `identity` owns the user account, roles, and OTP challenge lifecycle.
- `worker` and `employer` own their role-specific profiles.
- `jobs` owns postings and searchable coarse location.
- `applications` owns application and saved-job relationships.
- `verification` owns requests and references to private documents.
- `trust` and `administration` own reports, moderation outcomes, suspension
  decisions, and append-only admin audit events.
- MySQL stores structured data; verification files live in private object
  storage, with only opaque object keys and minimal metadata in MySQL.

See [database-design.md](database-design.md) for proposed tables and constraints.

## Authentication and authorization model

- Use Spring Security with server-side sessions and BCrypt password hashes.
- A verified phone number proves phone control only. It does not imply
  identity approval or account trust.
- Require CSRF protection for state-changing session-authenticated requests.
- Use `HttpOnly`, `Secure`, and appropriate `SameSite` session cookies in
  production.
- Enforce both role and ownership. For example, an employer can manage
  applicants only for their own jobs; a worker can view only their own
  applications; an admin capability is not inferred from a client-supplied
  role.
- Deny access by default. Suspended accounts cannot use protected user
  workflows.
- Verification documents and exact residential addresses use separate
  authorization checks, not just ordinary profile access.

## Search and location privacy

Jobs store searchable city, locality, and PIN/postal code as coarse location.
Search and public job DTOs must not include a street address, house number,
geographic coordinates precise enough to reveal a home, or private contact
details. Exact address data, if needed for a later hiring step, is stored
separately and returned only under a specifically approved sharing rule.

Worker preferred locations use the same normalized location components and
are private to the worker. Search results should not reveal a worker's precise
home location.

## OTP and identity-verification boundaries

### Phone OTP

The identity module creates a short-lived challenge and asks an OTP provider
adapter to deliver the code. Store a keyed verifier rather than a reusable
plaintext OTP; a normal unsalted hash is not sufficient protection for a
low-entropy code. Limit attempts and sends, expire challenges, and consume a
successful challenge once. The provider adapter hides vendor details from
business logic. OTP proves control of the challenged phone only.

### Identity verification

The verification module records purpose-specific consent, the request status,
review decision, and opaque references to private documents. Admin review is
an explicit workflow. It must not be triggered merely because a phone is
verified. Do not require or retain Aadhaar numbers or other high-risk
identifiers unless a separately approved legal and product need is documented.

## API conventions

- Prefix REST endpoints with `/api/v1/`.
- Use JSON DTOs, server-side session cookies, and CSRF protection for mutations.
- Return stable error codes and field-level validation messages without
  returning internal exception details.
- Use role-specific API authorization plus per-resource ownership checks.
- Public job responses expose only approved fields and coarse location.
- Do not serialize ORM entities directly.

See [api-specification.md](api-specification.md) for the proposed endpoint
inventory and access expectations.

## Deployment and configuration

The intended deployment uses Caddy, the static frontend, Spring Boot, and
MySQL on Oracle Cloud, orchestrated with Docker Compose. Only Caddy is
internet-facing by default. The API and database should be reachable only on
the private container/network boundary as appropriate.

Development, test, and production configuration are distinct. OTP credentials,
database passwords, session secrets, and object-storage credentials are
provisioned at runtime and never committed. Flyway migrations are the schema
change mechanism.

## Observability and failure handling

- Use structured operational logs with request/correlation IDs.
- Never log passwords, OTP codes, session IDs, full identity documents, or
  unnecessary personal data.
- Log admin actions to the durable audit table; ordinary application logs are
  not a replacement for audit records.
- Monitor API health, database connectivity, OTP delivery failures, storage
  failures, and suspicious request rates.
- External-provider outages must fail safely: do not mark OTP delivery or
  verification successful when it did not occur.

## Architecture decisions and open decisions

### Decisions for this design

1. **Modular monolith:** a single deployable backend reduces early operational
   complexity while preserving clear business boundaries.
2. **Same-origin frontend and API:** Caddy serves assets and proxies `/api/*`,
   so browser code needs no environment-specific API hostname.
3. **Server-side sessions:** this follows the project security requirements
   and supports cookie-based browser authentication with CSRF protection.
4. **Structured relational data in MySQL:** the supplied workflows require
   ownership, uniqueness, filtering, and auditable state transitions.
5. **Private document object storage:** binary documents should not be stored
   in public web roots or returned as public URLs.
6. **Separate coarse and private location data:** search needs a city/locality/
   PIN while public disclosure of exact home addresses is prohibited.

### Confirm before implementation

- Which identity documents and verification checks are acceptable, for each
  role, and what retention period applies?
- At what point, if any, may an exact employer address be shared, and does the
  worker need to consent first?
- What salary currency and allowed payment frequencies should be supported?
- What are the rules for multiple accepted applicants, application withdrawal,
  job edits after applications, and job expiry?
- Which jurisdictions and privacy/consumer/employment rules apply?
- Are admins required to use multi-factor authentication?
- Which OTP and object-storage providers will be used, and where will they run?
