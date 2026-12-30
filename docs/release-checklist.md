# Release checklist

**Decision rule:** Do not merge or deploy while any Critical/High image finding,
required approval, or production-readiness item is unresolved. A checked item
requires dated evidence; local results and successful PR checks do not substitute
for a successful main-branch candidate run.

## Before merge

- [ ] Required application, integration, frontend, operations, and restore tests pass.
- [ ] Both PR container images build for ARM64 and Trivy scans complete.
- [ ] No Critical or High vulnerability remains in either image. Scanner failures
      also block; no finding is suppressed or waived without verified evidence.
- [ ] Scan reports have been reviewed, including package origin and fix status.
- [ ] Changes have required human review; branch protection and required checks
      are confirmed by a repository owner.
- [ ] No production deployment has been triggered from a feature/PR build.

## Main-branch candidate

- [ ] The authorized PR is merged and the main-branch CI run succeeds.
- [ ] The run is a `push` to `main` from the intended repository and source SHA.
- [ ] Both production image digests are full `sha256:` references from that run.
- [ ] Trivy scanned those exact registry digests for `linux/arm64`; no Critical,
      High, or scanner error remains.
- [ ] Retain/review the `release-candidate` artifact: Trivy JSON, CycloneDX
      SBOMs, candidate manifest, and source/digest metadata. Confirm Buildx
      SBOM/provenance attestations are present for both images.
- [ ] Record the successful CI run ID and the exact backend and frontend digests.
      Never substitute SHA tags, local image IDs, or digests from another run.

## Production environment and infrastructure

- [ ] `main` is protected; the GitHub `production` environment is restricted to
      protected branches, has at least one required reviewer, and prevents
      self-review. The workflow's protection-rule check passes.
- [ ] Authorized reviewers and deployment operators are identified; credentials
      are least-privilege, current, and stored in their intended secret stores.
- [ ] OCI Always Free eligibility, region capacity, quota, budget, and service
      terms are verified before resource creation. No unapproved paid resources.
- [ ] VM hardening, firewall/NSGs, SSH restrictions, private HeatWave endpoint,
      TLS identity verification, runtime/backup database users, and migrations
      are verified.
- [ ] Domain/DNS, public HTTPS, certificate issuance/renewal, and HTTP redirect
      are verified.
- [ ] Server-side application/SMS secrets, truststore, backup encryption,
      offsite read-back, retention, alerting, and restore procedures are ready.
- [ ] Evidence storage privacy, access controls, retention/deletion, and recovery
      have an approved production design.

## Deployment and acceptance

- [ ] Dispatch with the successful main CI run ID and the exact digest pair
      recorded above. The manifest/run/reviewer checks pass without bypass.
- [ ] Existing-release backup completes; first-release exception is reviewed.
- [ ] Backend and frontend run from the exact digest references and become healthy.
- [ ] Workflow public HTTPS/API, redirect, cookie, and CSRF smoke checks pass.
- [ ] Complete the synthetic/staff worker, employer, and admin scenarios in
      [`go-live-checklist.md`](go-live-checklist.md), including persistence and
      authorization checks. Do not use real users' personal data for testing.
- [ ] Verify backup, monitoring, alert routing, operator access, and rollback
      readiness. Confirm rollback compatibility with current database migrations.
- [ ] Record deployed image digests, source CI run, approval, test evidence,
      operator, UTC time, and only the verified public URL.
- [ ] Update user-facing deployment status only after the real service is verified.

## Current assessment

The current assessment is **STOP**. Image findings remain unresolved, the new
workflow has not produced a successful main-branch candidate artifact, PR #1 is
still open/draft, and the production environment/infrastructure are unconfigured.
See [`deployment-report.md`](deployment-report.md) for the dated evidence.
