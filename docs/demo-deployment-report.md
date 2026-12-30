# Public Demo Deployment Report

**Assessment date:** 2026-12-29

**Status:** Synthetic demo account creation is deployed and verified on the feature branch.

## Public URLs

- **Frontend:** <https://maid-job-portal-p1yd8j27z-harsh-jha23.vercel.app/>
- **Backend:** <https://maid-job-portal-api.onrender.com/>
- **Backend readiness:** <https://maid-job-portal-api.onrender.com/actuator/health/readiness>

The Vercel frontend URL is the unique preview deployment from report commit
`5fc50ce` on `feat/portal-implementation`; its application assets are unchanged
from `605e255`. This exact deployment domain is the only Deployment Protection
Exception; project-wide Vercel Authentication remains enabled for all other
deployments. Render is on the Free plan and is serving commit `605e255`.

## Verification results

| Area | Result |
|---|---|
| Backend Maven verification | **Passed:** 4 tests, 0 failures, 0 errors. Command excluded `AuthenticationIntegrationTest` and `BackendMySqlIntegrationTest`; this is not a full backend-suite result. |
| Synthetic account integration test | **Passed locally:** `DemoDeploymentIntegrationTest`, 2 tests, including account creation/login, independent worker/employer sessions, role denial, and admin/legacy-registration restrictions. |
| Demo REST/security workflow | **Passed locally:** seeded worker and employer journeys, synthetic worker/employer account creation and independent sessions, role restrictions, restricted admin verification walkthrough, CSRF/session behavior, and blocked OTP and identity-document paths. |
| Security primitive tests | **Passed:** 3 tests. |
| Frontend static-safety tests | **Passed:** 4 tests covering synthetic account forms, hidden/disabled verification and recovery flows, and the API proxy. |
| Frontend JavaScript | **Passed:** all 7 shipped JavaScript modules pass `node --check`. |
| Local Docker smoke test | **Passed:** demo profile readiness is `UP`; public Bengaluru search returns the seeded listing. |
| Render deployment | **Passed:** Free Docker service is Live on commit `605e255`; readiness returned `{"status":"UP"}`; active Spring profile is `demo`; H2 database and seeded listing were confirmed. |
| Vercel deployment | **Passed:** preview deployment from commit `5fc50ce` is Ready and its unique URL is publicly accessible. The app code is unchanged from the tested `605e255` deployment. |
| Hosted API proxy | **Passed:** Vercel same-origin `/api/v1` search returns the seeded job; worker login/profile, employer login/jobs/applicants, and admin login/statistics/verification queue succeed with session cookies and CSRF. |
| Hosted synthetic signup | **Passed:** worker and employer demo accounts were independently created (HTTP 201), signed in (HTTP 200), and opened their role-specific dashboards; the employer session was denied worker-profile access (HTTP 403). |
| Deployment protection | **Passed:** only `maid-job-portal-p1yd8j27z-harsh-jha23.vercel.app` is listed as unprotected; project-wide Vercel Authentication remains enabled. |
| Hosted restrictions | **Passed:** admin user management, reports, and evidence access return 403; OTP challenge and identity submission are blocked. Authenticated profile responses include `Cache-Control: private, no-store, max-age=0`. |

The hosted worker and employer dashboards rendered the seeded account and job
data. The restricted-admin dashboard showed synthetic aggregate data and its
verification walkthrough. No hosted identity decision was submitted, so the
public demo’s seeded request remains available for visitors.

## Demo configuration and safeguards

- The `demo` Spring profile uses `jdbc:h2:mem:saathi_demo` with Hibernate
  `create-drop`; Flyway is disabled only for this profile.
- H2 is in-memory. **All demo-created data resets when the backend restarts or
  redeploys.** The seeded synthetic accounts and sample records are recreated
  at startup.
- Demo logins:

  | Role | Synthetic login ID | Password |
  |---|---|---|
  | Worker | `+15550100101` | `WorkerDemo#2027` |
  | Employer | `+15550100102` | `EmployerDemo#2027` |
  | Restricted admin | `+15550100103` | `AdminDemo#2027` |

- OTP/SMS, legacy personal-data registration, password recovery, real
  identity-document submission, and worker photo uploads are disabled.
- Demo-only worker and employer account creation accepts only a temporary
  password and assigns a fictional login ID from the reserved
  `+1-202-555-0100`–`+1-202-555-0199` range. No real phone number or personal
  profile details are requested. Admin accounts cannot be created this way. The
  local integration test verifies separate worker and employer sessions retain
  their own roles.
- Admin access is limited to aggregate statistics and a synthetic verification
  walkthrough. Evidence access, account management, reports, and other
  administrative routes are denied.
- Session authentication, CSRF protections, role authorization, secure session
  cookies, and non-cacheable API responses remain enabled.
- The frontend uses relative `/api/v1` paths and a same-origin rewrite to the
  Render backend. The production backend profile and production workflow have
  not been changed.
- Never enter personal, financial, or identity information in this demo.

## Hosting notes

- Render Free may spin down while idle, which can delay the first request after
  inactivity.
- Vercel’s injected preview feedback script was blocked by the site’s strict
  Content Security Policy in the test browser. Application pages and API flows
  still loaded and passed the checks above; the CSP was not weakened.
- The deployment is on a Vercel preview URL, not a custom domain or the
  project’s production deployment.
