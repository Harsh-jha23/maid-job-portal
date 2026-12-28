# Saathi frontend

Static, multi-page HTML5/CSS3/vanilla JavaScript frontend. No framework,
bundler, or external UI dependency is used.

## Run locally

Run the complete MySQL, Spring Boot, and same-origin Caddy stack from the
repository root:

```powershell
docker compose -f docker-compose.yml up --build -d
```

Then open `http://localhost:8080/`. If port 8080 is occupied, set
`$env:LOCAL_HTTP_PORT` to another host port (for example `8082`) before starting
Compose. The API client
uses relative `/api/v1/` paths, so serving this directory by itself does not
provide a working backend integration.

## Page map

| Area | Pages |
|---|---|
| Public | `index.html`, `about.html`, `how-it-works.html`, `contact.html`, `jobs.html`, `job-details.html` |
| Worker | `worker-register.html`, `worker-login.html`, `password-recovery.html`, `account-security.html`, `worker-dashboard.html`, `worker-browse-jobs.html`, `worker-saved-jobs.html`, `worker-applications.html`, `worker-profile.html`, `worker-edit-profile.html`, `worker-verification.html` |
| Employer | `employer-register.html`, `employer-login.html`, `password-recovery.html`, `account-security.html`, `employer-dashboard.html`, `employer-profile.html`, `employer-create-job.html`, `employer-edit-job.html`, `employer-manage-jobs.html`, `employer-applicants.html` |
| Admin | `admin-login.html`, `admin-dashboard.html`, `admin-users.html`, `admin-job-moderation.html`, `admin-verification-review.html`, `admin-reports.html` |

Worker and employer registration use an inline phone-verification step so
registration fields and passwords remain in page memory rather than being
placed in a URL or browser storage. Password recovery uses its own OTP flow.

## Frontend structure

```text
frontend/
  assets/
    css/styles.css        Design tokens, components, responsive layouts
    js/
      app.js              Frontend entry point
      app-shell.js        Shared header, footer, and role navigation
      api.js              Central relative-URL REST client
      config.js           Same-origin API base
      forms.js            Client-side validation and form flows
      pages.js            Page rendering and interactions
      ui.js               Shared escaping, status, loading, empty, error, toast UI
  tests/fixtures/          Fixtures and adapter retained for isolated UI tests
  *.html                  Semantic, independently addressable pages
```

`api.js` is the only module that calls `fetch`. It uses `API_BASE = "/api/v1"`
and same-origin credentials; it does not contain a production hostname. All
production pages use the backend. A failed API call shows an error state and
never falls back to fixtures. The Compose frontend image copies only production
modules; `tests/fixtures/` is not shipped.

The API client uses the implemented contracts:

| Frontend area | API operations |
|---|---|
| Public/worker job search and details | `GET /api/v1/jobs`, `GET /api/v1/jobs/{jobId}` with location/pay filters and database pagination |
| Registration and phone verification | `POST /api/v1/auth/otp-challenges`, `POST /api/v1/auth/otp-challenges/{challengeId}/verify`, `POST /api/v1/auth/worker-registrations`, `POST /api/v1/auth/employer-registrations` |
| Login and session | `POST /api/v1/auth/sessions`, `GET /api/v1/auth/session`, `DELETE /api/v1/auth/session` |
| Password security | `PUT /api/v1/auth/password`, `POST /api/v1/auth/password-recovery` |
| Worker profile | `GET/PUT /api/v1/worker/profile` |
| Worker applications and saved jobs | Apply, list/detail, withdraw, timeline, save/remove: `/api/v1/jobs/{jobId}/applications`, `/api/v1/worker/applications`, `/api/v1/worker/saved-jobs` |
| Employer profile and job management | `/api/v1/employer/profile`, `/api/v1/employer/jobs` (create, edit, publish, pause, reopen, fill, archive) |
| Employer applicant workflow | List/profile/status transitions: `/api/v1/employer/jobs/{jobId}/applications` |
| Verification | Worker/employer verification requests and private document upload endpoints |
| Admin | `/api/v1/admin/users`, `/api/v1/admin/jobs`, `/api/v1/admin/verification-requests`, `/api/v1/admin/reports`, and `/api/v1/admin/statistics` |

Request/response fields, application transitions, and search parameters are
documented in [`../docs/api-specification.md`](../docs/api-specification.md).
Reporting, job moderation, verification review, and audit history are also
connected to the implemented backend routes.

## Session and privacy notes

- Authentication uses server-side sessions and `HttpOnly` cookies. The browser
  does not store session identifiers, passwords, OTPs, or bearer tokens.
- Unsafe requests fetch and send the server's CSRF token. A `401` on a protected
  page returns to the appropriate sign-in screen; role authorization remains
  enforced by Spring Security.
- Public job cards show coarse location only. Exact residential addresses and
  private identity evidence are not rendered in public views.
- Fictional fixtures remain under `tests/fixtures/` for isolated UI tests; they
  are not imported by production pages or included in the Docker image.

## Accessibility and responsive behavior

- Pages use semantic landmarks, heading hierarchy, explicit form labels,
  keyboard-visible focus, skip navigation, live status messages, and accessible
  mobile navigation.
- Layouts are mobile-first with breakpoints for small phones, tablets, and
  desktop. Reduced-motion preferences are respected.
- Client-side validation improves usability only. Backend validation and
  authorization remain authoritative for every request.
