# Public Demo Deployment Report

**Assessment date:** 2026-12-29

**Status:** Not deployed — no public URL is available.

## Summary

The demo configuration and local release checks are in place, but the public
demo is **not ready to announce**. Local code, integration, migration, frontend
static-safety, and backend-image vulnerability checks passed. The existing
Vercel project is configured to serve `frontend/`, but no new deployment was
made and Vercel login protection remains enabled. No Render service has been
created. The existing TiDB Starter cluster was updated for the demo: its
allow-all firewall rule was replaced with Render's published Singapore
geofeed ranges (`74.220.52.0/24`, `74.220.60.0/24`, and
`131.149.160.0/24`), and an empty `saathi_demo` schema was created. These
regional ranges are shared; compare them with the actual service-specific
outbound list after creating Render. No application JDBC connection, cloud
migration, or seeded write has been verified.

The TiDB overview still showed Free spend, 0 RU, and 0 MiB row/columnar
storage after the schema creation. The saved spending limit remains
**unverified**; no billing, payment, plan, or cluster settings were changed.

The demo path is separate from the production deployment workflow. The Render
Blueprint uses the free plan, Singapore region, and automatic deploys disabled.
No production workflow was invoked; pre-existing production-workflow changes
in the working tree were preserved.

## Verification results

| Area | Result |
|---|---|
| Maven verification | **Passed:** 35 tests, 0 failures, 0 errors, 0 skipped |
| Authentication tests | 26 passed |
| MySQL integration tests | 5 passed on MySQL 8.4 using Testcontainers |
| Demo integration | 1 passed: seeded worker/employer journeys, restricted admin verification review, session/CSRF behavior, API no-store headers, and blocked OTP, registration, identity-evidence, profile-photo, admin-evidence, user-management, and report paths |
| Security primitive tests | 3 passed |
| Flyway | All 7 migrations applied successfully to local MySQL 8.4 |
| Frontend static-safety tests | **Passed:** 3 tests for hidden demo-only flows, visible upload controls, and the Vercel API proxy |
| Frontend JavaScript | All 7 shipped JS modules pass `node --check` |
| Configuration | Vercel JSON parsed; Vercel root directory set to `frontend/`; Render Blueprint specifies Free/Singapore with auto-deploy disabled |
| Hosted/browser acceptance | **Not run:** no new Render/Vercel deployment or public demo URL exists |
| TiDB TLS/JDBC/migration acceptance | **Not run:** endpoint is identified and `saathi_demo` exists, but deployment credentials are still being prepared |

The demo test verifies that OTP delivery, account registration, and password
recovery are blocked in demo mode. The visible registration, recovery, OTP, and
identity-upload entry points are removed or hidden in the static demo pages.
The frontend landing page identifies all demo accounts as synthetic and warns
visitors not to enter personal or identity information.

## Backend image scan

The Render-target backend was built locally from `backend/Dockerfile` for
`linux/amd64`. The image was scanned without vulnerability suppressions or
ignore rules.

- Image: `saathi-demo-backend:local`
- Local image ID: `sha256:290fd2774687c70776f3b3cca703614ee5b1c276cc692c43dfd9a7139a437ffe`
- Platform: `linux/amd64`
- Trivy 0.77.0: 0 Critical, 0 High, 47 Medium, 13 Low
- Docker Scout 1.28.0: 27 findings across 13 packages; the Critical/High gate
  returned no findings.
- Scan evidence is local at
  `%LOCALAPPDATA%\Temp\opencode\maid-job-portal-scans-20261229\`:
  `trivy.json` and `scout.sarif.json`.

The two scanners report different total findings; both report no Critical or
High findings for this image. The final image contains Ubuntu `zlib1g` 1.3.dfsg;
neither final backend scan reported a zlib vulnerability.

## Frontend artifact and zlib disposition

Vercel serves the existing HTML/CSS/vanilla-JavaScript frontend as static files.
It does not use the frontend's prior Caddy Docker image. There is no
`package.json`, JavaScript lockfile, bundler, or third-party UI dependency in
the frontend tree. Therefore, the earlier vulnerability reports for the
frontend container are not scans of the artifact that Vercel would serve and
are not being carried over as static-site findings.

The earlier frontend-container SBOM records Alpine `zlib 1.4-r0`. Alpine's
tracker lists that package version as fixed for `CVE-2026-4738`, while the
advisory description references GDAL code. That package/advisory applicability
mismatch remains unreconciled. No finding was suppressed: this status is
documented as a discrepancy for the obsolete frontend container, not as a
finding in the Vercel static artifact.

## Demo safeguards

- Synthetic worker, employer, and restricted-admin accounts and records are
  seeded by the demo profile.
- OTP/SMS, registration, password recovery, identity-document submission, and
  worker photo uploads are disabled.
- Demo admin access is limited to aggregate statistics and the synthetic
  verification walkthrough. Admin evidence access, account management, reports,
  moderation, and other administrative routes are denied.
- API responses are marked non-cacheable; the Vercel proxy is same-origin and
  the frontend continues to use relative `/api/v1` paths.
- The Render service uses `PORT`, readiness health checks, and the `demo`
  Spring profile.
- The TiDB datasource configuration requests certificate and hostname
  verification (`sslMode=VERIFY_IDENTITY`) and TLS 1.2 or 1.3. Those settings
  have not been tested through the application against the live TiDB cluster.

## Remaining blockers before deployment

1. Finish preparing the ignored `backend/.env.render` deployment-only secrets;
   never add that file or its values to Git or this report.
2. Create the Free Render service, compare its dashboard-reported outbound IPs
   with the TiDB Singapore allowlist, and narrow/update the rules if needed.
3. Verify the JDBC/TLS connection and all Flyway migrations against the existing
   Starter cluster, then check spend/quota. Keep paid usage disabled.
4. Configure Vercel `BACKEND_URL`, deploy the feature-branch demo, and expose
   it publicly only after hosted checks pass.
5. Verify the public site, login/session/CSRF behavior, worker and employer
   journeys, restricted-admin walkthrough, non-cacheable API responses, health
   check, and disabled OTP/document flows before publishing a URL.

Until those checks pass, there is no public demo URL to report.
