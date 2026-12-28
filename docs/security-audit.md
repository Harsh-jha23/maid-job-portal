# Security Audit

**Assessment date:** 2026-12-29
**Scope:** Repository configuration and implementation review, backend integration/security tests, local Compose runtime checks, and Docker Scout scans of locally built images.
**Conclusion:** **Not a clean audit.** Security controls and a synthetic isolated restore test are present, but image vulnerability findings and production operational gaps remain. See [production release assessment](production-release-report.md) for the current release decision. This is an engineering review, not a certification or penetration test.

## Findings

| Priority | Finding | Evidence | Recommended action |
|---|---|---|---|
| **Critical / High** | Built web and backend images contain vulnerable packages. | Docker Scout 1.28.0 reported the web image with 15 vulnerable packages and severity buckets `1C / 30H / 15M / 1L / 7?`; the backend image had 1 vulnerable package with `4H / 2M / 1L` (the `golang/stdlib` package). Scout's web-image headline total and displayed severity buckets did not reconcile. Scout reported the current Caddy and Temurin base-image tags as up to date and gave no newer web tag recommendation. | Establish a release gate for image scanning; identify package/CVE applicability and remediations with current scanner data; rebuild and rescan after upstream fixes. Do not treat “base tag up to date” as “no vulnerabilities.” |
| **High** | Production evidence storage and recovery are not production-complete. | Evidence currently uses `LocalPrivateEvidenceStorage` on a mounted local volume. The synthetic isolated backup/restore test passed, but no production backup, OCI upload/read-back, production-copy restore, malware scanning, retention/deletion operations, or recovery objective has been verified. | Select managed private object storage or a hardened equivalent; define encryption/key management, malware scanning, retention/deletion, protected backups, and tested production-equivalent restore procedures before production use. |
| **Medium** | Frontend workflow coverage is manual and incomplete. | No full automated browser E2E suite was found. Responsive viewport checks, accessibility scoring, and some admin/employer final-state actions were not completed. | Add deterministic end-to-end tests for registration/login, job/application lifecycle, verification decisions, reports, and account actions; add mobile viewport and accessibility checks to CI. |
| **Medium** | Production SMS delivery is an integration boundary, not a verified operational service. | Production uses a configurable HTTPS HTTP provider adapter, but no real provider credentials or delivery test were used. | Validate provider contract, delivery failures/retries, secrets rotation, monitoring, abuse controls, and privacy obligations in a non-production provider environment. |

## Controls observed and tested

- **Authentication and authorization:** server-side session auth, role-scoped endpoint rules, generic invalid-credential responses, session rotation on login, logout invalidation, and active-session revocation after suspension/password change. Integration tests exercise role denial and session behavior.
- **CSRF:** state-changing requests require CSRF tokens; integration tests cover missing-token denial.
- **OTP:** one-time grant handling, expiry, attempt lockout, resend throttling, and separate phone-verification flow are covered by backend tests. OTP/rate-limit values are stored as keyed hashes; the pepper is rejected if shorter than 32 bytes.
- **Password handling:** BCrypt encoding and password policy primitives are covered by tests. Authentication responses do not retain credentials in the session security context.
- **Privacy and authorization:** private profile fields are omitted from public projections; admin-only operations and private verification evidence have backend authorization checks and audit events.
- **Verification file access:** the download route is public by design, but access is capability-based: high-entropy random token, only a keyed hash persisted, two-minute expiry, single use, and an audit record on grant creation. It is not a conventional public file path or user-ID lookup. The live smoke probe only checked rejection of a malformed token, not valid-token lifecycle end-to-end.
- **Database:** schema changes are versioned through seven Flyway migrations; clean MySQL 8.4 migration/integration tests passed.
- **Error responses:** unauthenticated private API probes returned 401, and health endpoints did not expose database credentials in tests.
- **HTTP headers:** the Caddy frontend now sets a restrictive same-origin CSP, `frame-ancestors 'none'`, Referrer-Policy, Permissions-Policy, X-Content-Type-Options, and X-Frame-Options. Runtime checks confirmed the headers and that Caddy does not duplicate the two headers also emitted by the backend.

## Configuration changes made during this assessment

- Changed the implicit Spring profile from `dev` to `prod`; production secrets/configuration are now required unless a profile is selected explicitly.
- Removed tracked default database, root, and OTP secret values from Compose configuration. Local environment templates contain empty secret fields, and Compose fails fast when required values are missing.
- Disabled admin bootstrap by default and made local bootstrap opt-in through `.env`.
- Bound the Compose web port to loopback instead of all interfaces.
- Set the default session cookie to Secure, with an explicit insecure-cookie override confined to the local `dev` profile.
- Added Caddy response security headers and documented that the local `dev` profile exposes development OTPs and must not be exposed to untrusted networks.

The local Compose stack intentionally selects `dev` for development OTP visibility and OpenAPI access; its published web port is loopback-only. Do not use that profile as a public deployment configuration.

The ignored local `.env` files retain the existing Compose database credentials needed to preserve the already-initialized local volume; those values are not in tracked files and must not be reused outside this local test environment. New environment templates have no preset passwords or OTP pepper.

## Audit limits

No external penetration test, source-code static analyzer, dependency-specific Java CVE scanner, load test, real SMS delivery test, production secret manager review, production backup restore, or responsive browser emulation was completed. A synthetic isolated restore test did pass; it does not demonstrate production backup availability or recovery. Docker Scout results are point-in-time image findings; they do not prove exploitability or non-exploitability. CVE totals/severity classifications should be rechecked against current upstream advisories before release.
