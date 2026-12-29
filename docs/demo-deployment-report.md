# Public Demo Deployment Report

**Assessment date:** 2026-12-29
**Status:** Not deployed — no public URL is available.

## Summary

The demo is configured to run with an isolated H2 in-memory database. It does
not use TiDB, MySQL, another external database, or paid infrastructure. The
existing production datasource and deployment workflow are unchanged.

Local validation is passing, including the demo-profile REST/security workflow
and frontend safety checks. No Render service has been created and no new Vercel
deployment has been published. The Vercel project root is set to `frontend/`;
its existing deployment protection and public accessibility must be checked
before the demo can be announced.

The Render Blueprint on `feat/portal-implementation` describes a Docker web
service on the Free plan in Singapore, with automatic deploys disabled and a
readiness health check. This file is configuration only; it is not evidence
that a hosted service exists or is healthy.

## Local verification

| Area | Result |
|---|---|
| Backend Maven verification | **Passed:** 4 tests, 0 failures, 0 errors. Command excluded `AuthenticationIntegrationTest` and `BackendMySqlIntegrationTest`; this is not a full backend-suite result. |
| Demo REST/security workflow | **Passed:** seeded worker and employer journeys, job search and posting, restricted admin verification walkthrough, role restrictions, CSRF/session behavior, and blocked OTP and identity-document paths. |
| Security primitive tests | **Passed:** 3 tests. |
| Frontend static-safety tests | **Passed:** 3 tests covering hidden/disabled demo flows and the API proxy. |
| Frontend JavaScript | **Passed:** all 7 shipped JavaScript modules pass `node --check`. |
| Backend Docker image | Built locally for Linux AMD64. Hosted startup has not been verified. |
| Hosted/browser acceptance | **Not run:** no Render service or public Vercel deployment exists. |

## Demo configuration and safeguards

- The `demo` Spring profile uses `jdbc:h2:mem:saathi_demo` with Hibernate
  `create-drop`; Flyway is disabled only for this profile.
- H2 is in-memory. **All demo-created data resets when the backend restarts or
  redeploys.** The seeded synthetic accounts and sample records are recreated
  at startup.
- Demo logins:

  | Role | Phone | Password |
  |---|---|---|
  | Worker | `+15550100101` | `WorkerDemo#2027` |
  | Employer | `+15550100102` | `EmployerDemo#2027` |
  | Restricted admin | `+15550100103` | `AdminDemo#2027` |

- OTP/SMS, registration, password recovery, real identity-document submission,
  and worker photo uploads are disabled.
- Admin access is limited to aggregate statistics and a synthetic verification
  walkthrough. Evidence access, account management, reports, and other
  administrative routes are denied.
- Session authentication, CSRF protections, role authorization, secure session
  cookies, and non-cacheable API responses remain enabled.
- The frontend uses relative `/api/v1` paths and has a same-origin API proxy
  configuration. The production backend profile and production workflow have
  not been changed.
- Never enter personal, financial, or identity information in this demo.

## Remaining work before announcing a public URL

1. Commit and push only the reviewed demo changes on `feat/portal-implementation`;
   preserve `saathi-frontend.zip`, caches, and all secret/environment files.
2. Create the Render Free service from the feature branch and confirm the demo
   profile, startup logs, readiness endpoint, and REST responses.
3. Configure the Vercel frontend proxy to the actual Render service URL, deploy
   from `frontend/`, and confirm that visitors are not blocked by deployment
   protection.
4. Run hosted worker, employer, and restricted-admin flows, including session
   cookies, CSRF, role restrictions, non-cacheable responses, and disabled
   OTP/document-upload paths.
5. Record only verified HTTPS URLs and results here after those checks pass.

Until then, there is no public demo URL to report.
