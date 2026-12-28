# Test Report

**Assessment date:** 2026-12-29
**Environment:** local Docker Compose stack; MySQL 8.4
**Result:** The current source compiles and the isolated encrypted database/evidence/Caddy restore smoke test passed. Browser smoke coverage passed for the previously recorded journeys below. This is not a production-readiness certification.

## Summary

| Area | Result | Evidence / limitation |
|---|---|---|
| Backend automated tests | **Pass with integration-test limitation** | Latest Maven verify compiled all code and ran 34 tests, 0 failures/errors; 31 Testcontainers tests were skipped because the Maven container could not reach Docker Desktop's Ryuk socket. An earlier run completed all 34 with no skips. |
| MySQL and migrations | **Earlier pass; not re-executed in latest run** | The earlier MySQL 8.4 Testcontainers run validated all 7 Flyway migrations; the latest containerized run skipped integration tests. |
| Frontend and role workflows | **Smoke pass, partial** | Browser checks exercised the main worker/employer journeys and selected admin/report screens. See below; some final state-changing admin workflows remain unverified. |
| Runtime and Compose | **Pass** | Both Compose configurations validate; backend and web containers became healthy; Caddy config validates; frontend and API health endpoints returned HTTP 200. |
| JavaScript syntax | **Pass** | `node --check` passed for all frontend JavaScript modules. |
| Vulnerability scan | **Findings** | Docker Scout found known vulnerable packages in both built images; details are in [Security Audit](security-audit.md). |
| Responsive and load | **Not tested** | No viewport emulation or performance/load test was run. |
| Isolated backup/restore | **Pass (synthetic data only)** | Temporary MySQL 8.4 source/target containers and an isolated network tested age encryption/decryption, database restore, and evidence/Caddy archive restore. The test cleaned up only its own resources and did not access production or the existing local Compose database. |

## Backend test coverage

The automated suite consists of:

- `AuthenticationIntegrationTest`: registration, OTP expiry/replay/attempt limits, resend rate limits, login/session/logout/password-change behavior, CSRF, role restrictions, suspension/session invalidation, profile privacy, job/application flows, verification evidence, and administrative report/moderation behavior.
- `BackendMySqlIntegrationTest`: clean MySQL migrations and indexes, job search filters and paging, health endpoints, API documentation in test profile, and unauthenticated error responses.
- `SecurityPrimitiveTest`: security hashing, password policy, and phone normalization.

The earlier complete Maven run reported:

```text
Tests run: 34, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

The earlier Testcontainers run launched fresh MySQL 8.4 instances for the
integration test classes. The latest Maven run compiled the new operations and
logging code successfully but skipped 31 Testcontainers tests because the
containerized runner could not reach Docker Desktop's forwarded Ryuk socket.
Neither run used or cleared the existing Compose database volume.

## Browser and runtime checks

Prior interactive smoke checks on the local Compose stack verified:

- Worker and employer registration and sign-in.
- Worker/employer profile updates.
- Employer job creation/publication; worker job search, save, and application.
- Employer applicant shortlisting.
- Admin dashboard statistics.
- Report submission and admin report resolution.

Additional runtime checks confirmed the public landing page and admin dashboard rendered, Compose services started, `/api/v1/health` and `/actuator/health` returned 200, and unauthenticated requests to `/api/v1/admin/statistics` and `/api/v1/worker/profile` returned 401. The invalid private-file token probe was rejected (400); this did not exercise a valid, correctly shaped capability token.

The backend was restarted during configuration hardening, which invalidated the browser's pre-existing admin session. As a result, direct browser verification of employer acceptance, verification decisions, and admin account suspension/reinstatement was not completed in this pass. Related server-side behavior is partly covered by the integration tests, but that is not equivalent to a full UI acceptance test.

## Frontend quality limitations

- There is no automated browser end-to-end suite; `frontend/tests` contains isolated test/mock fixtures, not a full workflow runner.
- The browser environment did not provide Lighthouse or viewport emulation, so responsive layout and accessibility scores are not reported.
- No concurrency, load, soak, or production-like latency test was performed.
- The production SMS provider was not configured or exercised.

## Deployment and recovery checks

Compose configuration validation passed for the root stack and backend MySQL helper. The local web port is bound to loopback (`127.0.0.1:8081` in the test environment). The root page returned 200 and included the configured CSP, Referrer-Policy, Permissions-Policy, X-Content-Type-Options, and X-Frame-Options headers.

The repository now includes scheduled backup/restore procedures and scripts.
The isolated synthetic restore test passed. No production backup artifact,
offsite OCI upload/read-back, or production backup restore was available to test.
The existing local Compose database volume was not used or modified.

## Docker deployment checks

The requested `docker-compose.yml` local stack was built and started. Port 8080 was already occupied by an unrelated local Python process, so the stack was tested at `http://localhost:8082` using `LOCAL_HTTP_PORT=8082`; 8080 remains the default in the Compose file and `.env.example`.

- MySQL and Spring Boot became healthy; Caddy became healthy after backend readiness.
- The backend ran as UID/GID `10001:10001`; its container port and the MySQL port had no host bindings. Only Caddy published a host port, bound to loopback.
- Frontend root, `worker-register.html`, and the JavaScript asset returned 200. `/api/v1/health` returned `UP`; a paginated `/api/v1/jobs?page=0&size=1` request returned successfully through Caddy.
- The API response included `Cache-Control: private, no-store`; the malformed private-file route was proxied and rejected with 400.
- CSRF bootstrap issued a `JSESSIONID` cookie (`HttpOnly=true`, `Secure=false` in local dev). A state-changing request without the token returned 403; the same incomplete request with `X-CSRF-TOKEN` reached request validation and returned 400.
- Backend and Caddy containers were restarted and returned to service; health/static checks passed afterward. The persistent MySQL volume remained present.
- Both Caddyfiles validated. Production Compose rendered successfully with test-only environment values and declared only `backend` and `caddy`, confirming there is no production MySQL service.

The actual Oracle VM, HeatWave private endpoint, database CA/truststore, production credentials, and publicly trusted HTTPS issuance were not available in this environment. Production Compose/Caddy syntax was validated, but production connectivity and TLS handshakes were not exercised.

## OCI delivery preparation checks

- Both GitHub workflow files and both Compose files parsed as YAML.
- All deployment shell scripts passed `bash -n`; the frontend JavaScript syntax
  checks passed, and the production/root Caddyfiles matched and validated.
- Docker Buildx successfully built both backend and frontend images for
  `linux/arm64`; the ARM64 Java 21 and Caddy executables ran under emulation.
- Production Compose rendered with placeholder environment values and declared
  only `backend` and `caddy`.
- A fresh `mvn verify` from a Maven container completed successfully, but the
  containerized Testcontainers runner could not reach Ryuk through Docker
  Desktop's forwarded socket; 31 integration tests were skipped in that local
  run. CI runs Maven directly on a GitHub-hosted runner with its Docker daemon,
  where those Testcontainers tests are expected to execute. The earlier local
  suite result recorded above was 34 tests with no skips.
- No OCI resource was provisioned, no production workflow was dispatched, and
  no public deployment URL was tested.

## Production operations validation

- All new deployment/backup/monitoring shell scripts pass `bash -n`; workflows,
  Compose YAML parsed. Systemd unit files were added but not verified on an
  Ubuntu systemd host.
- The isolated restore test passed for a synthetic MySQL 8.4 schema, evidence
  archive, and Caddy archive. Both temporary DB containers and their private
  anonymous volumes/network and synthetic files were removed by the test.
- An ARM64 backend container connected to a disposable MySQL 8.4 container,
  applied all seven migrations, returned `UP` from
  `/actuator/health/readiness`, and ran as UID/GID `10001:10001`. Both temporary
  containers and their private network were removed. The run used no host-published
  backend or MySQL ports.
- Spring Boot ECS structured logging, readiness health group (including DB),
  sanitized authentication/OTP/API-error events, host threshold monitoring,
  bounded Docker logs, SSH hardening, daily backup timer, OCI offsite storage,
  retention, and webhook notifications are implemented in code/config/docs.
- Cloud-dependent items remain unverified: the OCI Always Free bucket/quota and
  IAM permissions, HeatWave private network and matching client version,
  real credential permissions, webhook delivery, server timers/alerts,
  scheduled encrypted production backup/read-back, quarterly production-copy
  restore into an isolated OCI target, public HTTPS, and real user flows.
