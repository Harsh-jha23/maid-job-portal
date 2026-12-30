# Release blocker report

**Assessment date:** 2026-12-29

**Decision:** **NO-GO — release remains blocked**

**Scope:** Production GitHub PR/Actions evidence and Docker Scout scans of locally built ARM64 images. No production deployment, merge, or production workflow was performed. Separate demo-only TiDB firewall/schema and Vercel project-root changes are recorded in [the demo report](demo-deployment-report.md).

## Executive summary

Docker Scout 1.28.0 reported one Critical and 30 High findings in the locally built frontend image, and four High findings in the locally built backend image. The Critical is reported as `CVE-2026-4738` in Alpine `zlib 1.3.2-r1`, but its package/CVE applicability is not reconciled: Alpine's CVE page describes a GDAL component while listing `zlib 1.4-r0` as fixed. Keep the Critical gate open until the scanner mapping and package applicability are resolved with evidence; do not suppress it or claim exploitability from the scan alone.

The findings above were from earlier local image builds, not immutable production artifacts. The previous PR Actions run built and smoke-tested images but did not scan them or publish them. This branch now defines a fail-closed Trivy scan and digest-bound deployment path, but those workflow changes have not run in GitHub Actions. No production image digest is available.

## Verified repository and CI state

- PR [#1](https://github.com/Harsh-jha23/maid-job-portal/pull/1) is open and draft, from `feat/portal-implementation` to `main`.
- PR head: `472ad208a29db0d0e169ad47836e2074ba0c04e5`.
- `main` remains at `985aa36d8cf74d654062750aa78d90c8d94a1281`.
- Actions run [52389279468](https://github.com/Harsh-jha23/maid-job-portal/actions/runs/52389279468) completed successfully on the PR head. Backend tests, frontend checks, operations/restore test, and ARM64 image smoke checks passed.
- The prior `.github/workflows/ci.yml` run had no image vulnerability scan. The current workflow source now scans PR-built images and exact main registry digests; it has not been executed after modification.
- The prior run's downloadable artifacts are Buildx `.dockerbuild` records, not vulnerability scan reports.

## Image scan evidence

Scans used `docker scout cves --details --only-severity critical,high` against the local image tags. The IDs below are local Docker image IDs/config digests; they are **not** release registry manifest digests.

| Image | Local image ID | Platform | Scout result |
|---|---|---|---|
| `saathi-arm64-portal-frontend:latest` | `sha256:0cc1d633d4bda230dbf3e514eb0cb7efc23eb2430ec032c2cc9af0aa8c935a11` | `linux/arm64` | 1 Critical, 30 High; 187 packages |
| `saathi-arm64-portal-backend:latest` | `sha256:60c8c834f015836802d03ba61e703de50a7ae8b99e2ddd0c59e103186b6bc30c` | `linux/arm64` | 0 Critical, 4 High; 321 packages |

### Follow-up local rebuilds

The Dockerfiles were changed to update OS packages; the backend runtime base was
changed to `eclipse-temurin:21-jre-noble`. Docker builds completed locally for
ARM64, then Docker Scout 1.28.0 scanned these local images. The buildx digests
below identify only local image outputs; they are not published registry
digests or production candidates.

| Image | Local build digest | Platform | Follow-up Scout result | Follow-up Trivy 0.77.0 result |
|---|---|---|---|---|
| `saathi-arm64-portal-frontend:latest` | `sha256:6bd12e96735a166b0043b61d590974f4ee58dea3684a49a89706644085ec6b62` | `linux/arm64` | 0 Critical, 21 High, 12 Medium, 1 Low, 7 unspecified; 187 packages | 0 Critical, 9 High, 9 Medium, 1 Unknown |
| `saathi-arm64-portal-backend:latest` | `sha256:8cfb6de6dd2573b0f454da2b23837831265df4d02573a7f9932f7d1d3fa50d59` | `linux/arm64` | 0 Critical, 0 High, 24 Medium, 3 Low; 308 packages | 0 Critical, 0 High, 47 Medium, 13 Low |

The frontend's Scout report no longer lists the zlib Critical after the package
was upgraded to `1.4-r0`; however, keep the Critical disposition open until the
Scout/Alpine GDAL-to-zlib mapping is reconciled as required by the security
assessment. The frontend still has High findings, including Go modules in
Caddy. A new local Trivy scan of the Noble backend found no Critical/High
results; it is not a scan of a registry candidate. The earlier Trivy findings
on the Ubuntu 26.04 image do not apply as a scan result for this rebuilt image.

Trivy's local report finds nine frontend Highs in Caddy's embedded Go modules:

- `stdlib 1.27.3`: `CVE-2026-97044`, `CVE-2026-97048`, `CVE-2026-97049`,
  `CVE-2026-97050`, and `CVE-2026-97053` (fixed in the reported `1.27.5`
  range).
- `golang.org/x/net 0.60.0`: `CVE-2026-78661` and `CVE-2026-97044`.
- `github.com/go-jose/go-jose/v3 3.0.5`: `CVE-2026-116587`.
- `github.com/klauspost/compress 1.20.1`: `CVE-2026-116591` (Trivy reports
  `1.20.2` as fixed).

The Scout and Trivy totals differ; retain both reports and do not infer
non-applicability from a finding absent in one scanner.

The follow-up frontend report marks several OS-package fixes as available
(`curl 8.24.0-r0`, newer BusyBox 1.38.0-r* builds, and `musl 1.2.6-r6`), but
the refreshed Alpine 3.24 indexes used for the local rebuild still offered
`curl 8.23.0-r0`, `busybox 1.37.0-r35`, and `musl 1.2.6-r3`. The Go-module
findings are embedded in Caddy 2.11.9; no clean upstream Caddy image or
verified replacement was established. Do not force package versions or replace
the image with an unverified build merely to clear the scanner output.

### Critical — frontend

- Scout maps `CVE-2026-4738` to Alpine `zlib 1.3.2-r1` from Alpine 3.24.
- Scout-reported affected range: `<1.4-r0`; fixed version: `1.4-r0`.
- **Applicability discrepancy:** [Alpine's CVE tracker](https://security.alpinelinux.org/vuln/CVE-2026-4738) describes an out-of-bounds issue in OSGeo GDAL's `frmts/zlib/contrib/infback9` code, affecting GDAL before 3.11.0. Its package table lists `zlib 1.4-r0` as fixed, but does not establish that the installed Alpine zlib package contains the affected GDAL code. This report does not determine whether Scout's finding is exploitable or a package-mapping false positive.
- Required disposition: verify the exact Scout advisory mapping and affected code/package contents; then rebuild and rescan the exact candidate image. If determined non-applicable, retain the evidence and obtain the required security approval rather than suppressing the finding.

### High — frontend and backend

- Earlier frontend build: 30 High findings. Follow-up build: 21 High findings: 9 attributed to curl, 4 to Go stdlib, 3 to `golang.org/x/net`, 2 to BusyBox, and 1 each to go-jose, klauspost/compress, and musl.
- Earlier backend build: four High findings against `golang/stdlib 1.27.3`, including `CVE-2026-97050`, `CVE-2026-97048`, `CVE-2026-97047`, and `CVE-2026-97044`. Follow-up Noble build: no Critical/High findings in local Scout or Trivy.
- Scanner results require applicability and remediation review. Do not infer release eligibility from local rebuilds; exact published digest scans and the retained successful CI artifact remain mandatory.

## Release gates still open

1. Reconcile and disposition `CVE-2026-4738`; resolve all Critical/High findings on candidate images.
2. Execute the new CI workflow and verify its non-bypassable vulnerability scan of exact immutable frontend/backend release artifacts, retained Trivy JSON/CycloneDX reports, and SBOM/provenance attestations.
3. Merge is not authorized by this report. Keep PR #1 open until required checks and security gates pass and the user explicitly approves.
4. Build and scan images from the approved `main` commit; record registry manifest digests. The PR run did not publish these artifacts.
5. Other previously documented production gates—including private evidence storage and recovery, production OTP provider verification, admin MFA, privacy/legal readiness, and production acceptance—remain tracked in [the go-live checklist](go-live-checklist.md) and [production release assessment](production-release-report.md); this report does not mark them complete.

## Decision

**Do not deploy.** OS package/base-image updates have been made, but frontend Highs and the zlib Critical disposition remain unresolved, and the updated workflow has not produced an eligible candidate. Reconcile findings and scan exact candidate artifacts. Keep production deployment manual and real OTP delivery disabled until its separate verification and approval gates are satisfied.
