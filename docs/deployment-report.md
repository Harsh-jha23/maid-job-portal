# Production deployment readiness report

**Assessment date:** 2026-12-29

**Decision:** **STOP — not deployment-ready**

**Deployment status:** No production workflow was dispatched and no production deployment occurred. The existing demo Vercel project root was set to `frontend/`; the existing TiDB Starter cluster had its allow-all rule removed and an empty demo schema created. Those demo-only changes are tracked in [the public demo report](demo-deployment-report.md). No production URL or production image digest is claimed.

## Executive summary

The deployment remains blocked by unresolved Critical/High image findings, the absence of a successful run of the new scan workflow, the unmerged draft PR, and missing production environment/infrastructure configuration. The release path has been changed in code to scan immutable main-branch registry digests and to require the exact digest pair at deployment; those controls have not yet been exercised in GitHub Actions.

No live application JDBC/TLS connection, production HTTPS service, OTP delivery,
production user journey, backup, or restore was tested. Do not deploy or merge
as part of this production assessment.

## Workflow changes in this branch

| Workflow | Current behavior in source | Verification status |
|---|---|---|
| `.github/workflows/ci.yml` | PR images are built for ARM64 and scanned with Trivy. Main pushes build/publish multi-platform images, scan the exact backend/frontend registry digests for `linux/arm64`, fail on Critical/High or scanner errors, retain Trivy JSON, CycloneDX SBOMs, and a release manifest, and emit Buildx SBOM/provenance attestations. | Not executed on this branch after these changes; no eligible main-run artifact or registry digest exists. |
| `.github/workflows/deploy-production.yml` | Manual dispatch requires a successful main CI run ID and both full image digests. It verifies run metadata, manifest equality, retained reports/SBOMs, zero Critical/High entries, and a `production` environment restricted to protected branches with a required non-self-approving reviewer. It then deploys digest-qualified references and performs public HTTPS/CSRF smoke checks. | Not dispatched. Repository currently has no configured `production` environment or deployment credentials. |
| `deploy/deploy.sh`, `deploy/rollback.sh`, and `docker-compose.prod.yml` | Accept/pin the frontend and backend by `image@sha256:...`; persist and roll back the digest pair. | Shell syntax and Compose rendering passed locally. No production host behavior or rollback was exercised; no host was changed. |

CI is intentionally fail-closed. A successful PR build does not make an image eligible for production. A candidate is eligible only after its complete push-to-`main` CI run succeeds and its run ID and exact digest pair match the retained manifest.

Local validation after the changes: both ARM64 Docker builds completed, Java/Caddy executable smoke checks passed, both workflow YAML files parsed, all 23 embedded workflow Bash blocks and the operations scripts passed `bash -n`, Compose production configuration validated with placeholders, and all seven frontend JavaScript files passed `node --check`. The initial containerized Maven attempt skipped tests after Testcontainers could not connect to Ryuk; a subsequent host-side `mvn verify` completed with **35 tests, 0 failures, 0 errors, and 0 skipped**. The updated GitHub workflows have not been run.

## Image security evidence and blockers

- Docker Scout 1.28.0 initially reported the locally built ARM64 frontend with **1 Critical / 30 High** in its overview. After the Dockerfile package refresh, a follow-up local Scout scan reported **0 Critical / 21 High / 12 Medium / 1 Low / 7 unspecified**. Its original detailed output and overview did not reconcile.
- Trivy 0.77.0 scans of the rebuilt local ARM64 images found frontend **0 Critical / 9 High / 9 Medium / 1 Unknown** and backend **0 Critical / 0 High / 47 Medium / 13 Low**. The frontend Trivy Highs are Caddy-embedded Go modules (`stdlib`, `golang.org/x/net`, `go-jose`, and `klauspost/compress`). Trivy and Scout results differ; neither is a scan of a published registry candidate. Local reports are in `%LOCALAPPDATA%\Temp\opencode\image-scans\`: `backend-rebuilt-trivy.json`, `frontend-rebuilt-trivy.json`, `backend-rebuilt-sbom.cdx.json`, and `frontend-sbom.cdx.json`.
- Scout maps Critical `CVE-2026-4738` to Alpine `zlib 1.3.2-r1` and reports a fixed version, but the Alpine tracker describes GDAL code. Applicability remains unresolved; the Critical is not waived or marked fixed.
- The rebuilt frontend still has Scout Highs in Alpine `curl`, `busybox`, and `musl` packages and Go modules embedded in Caddy, including `stdlib`, `go-jose`, `klauspost/compress`, and `x/net`. Scout lists fixed versions for some OS packages, but the refreshed Alpine 3.24 package indexes available to the local build still offered `curl 8.23.0-r0`, `busybox 1.37.0-r35`, and `musl 1.2.6-r3`. Caddy's current upstream image tag did not provide a verified clean replacement during this assessment.
- Scout initially reported **four High** findings on backend Go stdlib `1.27.3`; a local Trivy scan of that earlier image also found High Ubuntu 26.04 package findings and Go stdlib findings associated with `/usr/bin/pebble`. After switching to the Temurin Noble runtime and refreshing packages, local Scout and Trivy report no Critical/High findings on the rebuilt backend. This is not a registry-digest scan.
- The Dockerfiles now update Ubuntu/Alpine packages. Local scans are not release approval. The frontend Highs and unresolved zlib advisory mapping remain blockers; CI must scan the exact published registry digests.

Detailed scan evidence and known limitations are recorded in [the release blocker report](release-blocker-report.md) and [the security audit](security-audit.md). Local Docker image IDs from earlier scans are not registry manifest digests and are not deployable release evidence.

## Repository and hosting readiness

- PR [#1](https://github.com/Harsh-jha23/maid-job-portal/pull/1) remains open/draft from `feat/portal-implementation` to `main`. The previously successful checks were on the feature SHA and did not publish main-branch production artifacts. No merge was performed.
- At inspection, GitHub listed no configured `production` environment and repository-level secret/variable lists were empty. Branch-protection inspection was unavailable (API returned 403 for this repository plan). Required checks and reviewer protections must be confirmed by an authorized repository owner.
- No OCI VM, private HeatWave endpoint, DNS record, public HTTPS origin, production secrets, SMS provider credentials, backup bucket, or monitoring endpoint was supplied or verified.
- The deploy workflow fails closed unless a required-reviewer rule exists on the `production` environment. Configure this protection before considering deployment; if the repository plan/visibility cannot support it, stop rather than bypass it.
- The OCI setup is manual and must remain within explicitly verified Always Free eligibility and quota. Do not create paid resources during this work.

## Current release gates

| Gate | Result | Evidence / next requirement |
|---|---|---|
| No unresolved Critical/High image findings | **FAIL** | Rebuilt frontend local scans show 21 High findings in Scout and 9 in Trivy; the zlib advisory mapping remains unreconciled even though the rebuilt image no longer triggers it. The rebuilt Noble backend has no local Critical/High findings, but exact registry-digest CI evidence is still required. |
| PR/main CI scan and candidate artifact | **NOT RUN** | Run the updated tests and CI through the authorized process. CI must complete with no Critical/High findings and retain JSON reports, SBOM/provenance, and manifest. |
| Exact candidate registry digests | **FAIL / unavailable** | No successful main CI run or digest manifest exists for this branch. Deploy inputs now require two full `sha256:` digests matching that artifact. |
| PR approved and merged | **FAIL** | PR #1 is open/draft. Obtain the required review and follow the protected repository process; no merge was performed. |
| Protected `production` environment | **FAIL / absent** | Create/configure the environment with at least one required reviewer, then provide approved SSH variables/secrets. The deploy job checks for this rule. |
| OCI infrastructure and public origin | **FAIL / unverified** | Provision only approved eligible resources after an authorized operator verifies region, quota, network, private database access, host hardening, and backups. |
| Public acceptance and operational recovery | **NOT RUN** | Run documented synthetic/staff acceptance, backup/restore, and recovery checks only after all prior gates pass. |

## Required next steps

1. Reconcile the remaining frontend Critical/High dispositions using current upstream advisories and both local image reports. Do not suppress or waive findings.
2. After image blockers are resolved, run the updated GitHub checks through the authorized PR process and obtain required review. Keep the PR unmerged until its checks pass and approvals are present.
3. After an authorized merge, require a successful push-to-`main` CI run. Retain its report/SBOM/provenance artifact and use only the two digest values in its candidate manifest.
4. Configure and verify the protected GitHub `production` environment, SSH deployment values, server-only application credentials, OCI network/database, public DNS/HTTPS, backups, and monitoring.
5. Only after every gate passes and deployment is explicitly approved, run the manual workflow with the successful CI run ID and the exact backend/frontend digests. Complete the documented public smoke and full acceptance procedures.

**Current outcome: STOP. No merge or deployment was attempted.**
