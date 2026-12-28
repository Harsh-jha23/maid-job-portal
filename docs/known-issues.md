# Known Issues and Release Risks

**Updated:** 2026-12-29

The current release decision and complete severity matrix are in [production-release-report.md](production-release-report.md). The entries below are historical assessment notes where indicated; the production release report takes precedence.

These are confirmed gaps or unverified areas from the current test/security assessment. A successful backend test run does not resolve these release risks.

## Release blockers / high priority

1. **Container image CVEs need triage and remediation.** Docker Scout 1.28.0 reported vulnerabilities in the locally built images:
   - Web image (`caddy:2-alpine`, reported runtime 2.11.9): 15 vulnerable packages; severity buckets reported as 1 critical, 30 high, 15 medium, 1 low, and 7 unclassified.
   - Backend image (`eclipse-temurin:21-jre`): one vulnerable `golang/stdlib` package with 4 high, 2 medium, and 1 low findings.

   Scout marked the detected base tags current and did not suggest a newer web tag. Its web-image headline total did not reconcile with the displayed severity buckets. Findings were not suppressed. Re-scan with current vulnerability data, determine package/CVE reachability, and update/rebuild when fixes are available. Do not ship without an explicit risk decision.

2. **Evidence storage/recovery is not production-ready.** The current storage implementation writes to a local filesystem volume. The synthetic isolated encrypted backup/restore smoke test passed, but no production backup, OCI upload/read-back, or production-copy restore was performed. Production still needs a hardened private evidence-storage design, encryption/key management, backup protection, retention/deletion, malware scanning, and a production-equivalent recovery exercise.

3. **Production SMS delivery remains unverified.** Production configuration requires an HTTPS SMS endpoint and credentials, but no provider was configured or tested. Validate provider payload/authentication, delivery behavior, failure handling, monitoring, and credential rotation before enabling real registrations.

## Test and product quality gaps

- No full automated browser E2E suite exists. Existing frontend test files are mock/fixture-oriented.
- Mobile/responsive viewport behavior and accessibility scores were not assessed; the desktop browser tool did not provide viewport emulation or Lighthouse in this environment.
- Employer application acceptance, verification decisions, and admin suspend/reinstate were not completed in the final UI smoke pass after the backend restart expired the prior admin session. Backend tests cover related security/workflow behavior, but the UI paths still need verification.
- No performance, concurrency, soak, or load testing was run.
- No valid private-evidence capability-token download was exercised end-to-end in the live stack during this pass. Backend integration tests cover short-lived, single-use evidence access.

## Local-development caveats

- The local Compose stack explicitly runs the `dev` profile, which returns development OTPs and enables API documentation. The port is loopback-bound by default; do not expose this profile or these endpoints to untrusted networks.
- Admin bootstrap is disabled by default. To enable it locally, use unique credentials in the ignored `.env`; do not commit secrets.
- The existing ignored local `.env` keeps the database credentials associated with the preserved local volume. Treat them as local test credentials only; replace them before reusing this environment for anything else.
- The isolated synthetic restore test did not access or modify the existing MySQL Compose volume. No production backup/restore was executed.
