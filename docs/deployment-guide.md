# Production deployment guide

This guide describes the gated CI-to-host release path. It does not provision
cloud infrastructure or authorize a deployment. Follow [`../deploy/README.md`](../deploy/README.md)
for Oracle Cloud account, VM, HeatWave, DNS, backup, and host setup. Deployment
must stop if any Critical/High image finding or other release blocker remains.

## 1. Prepare repository and environment

1. Keep changes on a reviewed feature branch. Do not deploy from a pull-request
   build or merge before required review and checks pass.
2. Configure GitHub Actions permissions so CI may publish GHCR images on pushes
   to `main` and upload its `release-candidate` artifact.
3. Protect `main`. In **Settings → Environments**, create `production`, restrict
   deployments to protected branches, add at least one required reviewer, and
   enable **Prevent self-review**. The workflow checks these rules and stops if
   they are absent. If the repository plan/visibility cannot enforce reviewers,
   do not bypass the check.
4. Configure environment variables `SERVER_HOST`, `SERVER_USER`,
   `SERVER_SSH_PORT` (optional; defaults to 22), and `PRODUCTION_URL`.
   Configure secrets `SERVER_SSH_PRIVATE_KEY` and `SERVER_KNOWN_HOSTS`.
   Verify the server host-key fingerprint independently. Database, SMS,
   truststore, and backup credentials stay on the production host.
5. Complete server-side configuration, least-privilege registry pulls,
   private HeatWave networking/TLS, DNS/HTTPS, encrypted offsite backup,
   restore checks, and monitoring as described in the OCI runbook.

## 2. Build and verify a release candidate

1. Open a pull request. CI runs application/operations checks, builds both
   ARM64 images, and scans them with Trivy. Critical/High findings and scanner
   errors fail the check. Reports are uploaded even when the vulnerability gate
   fails.
2. After authorized review and merge, CI builds/publishes the main candidate
   images for `linux/amd64` and `linux/arm64`. It scans the exact registry
   digests for the production `linux/arm64` platform and emits Buildx
   SBOM/provenance attestations.
3. Treat the images as production-eligible only if the entire main push run is
   successful. Inspect its `release-candidate` artifact, including the scan
    JSON, both CycloneDX SBOM files, and `release-manifest.json`. The manifest's
    source SHA and both full `sha256:` digests must match that run. Confirm the
    Buildx SBOM/provenance attestations are also present for the published images.
4. Do not use a commit tag, a PR image, a local Docker image ID, or a digest
   copied from another run as a deployment reference.

## 3. Dispatch the protected deployment

From **Actions → Deploy production → Run workflow**, provide:

- `ci_run_id`: numeric run ID for the successful push-to-`main` CI workflow.
- `backend_digest`: full `sha256:` digest from that run's manifest.
- `frontend_digest`: full `sha256:` digest from that run's manifest.

The workflow independently checks that the run was successful, was a push to
`main` in this repository, came from `.github/workflows/ci.yml`, and that the
provided digests exactly match its retained manifest. It also checks the
protected-branch, required-reviewer, and prevent-self-review environment rules.
The job then copies deployment scripts,
backs up an existing release, and invokes the host deployment script with
digest-qualified images only.

After both services become healthy, the workflow checks the public HTTPS
origin, API health, HTTP-to-HTTPS redirect, Secure/HttpOnly/SameSite session
cookie, and CSRF rejection/validation behavior. These checks are not a full
worker/employer/admin acceptance suite. Run the synthetic/staff acceptance
scenarios in [`release-checklist.md`](release-checklist.md) before announcing
launch. Record a public URL only after it has actually been verified.

## 4. Rollback and operational constraints

`deploy/deploy.sh` requires a backend digest, frontend digest, and GHCR
namespace. It does not build images. Successful digest pairs are recorded in
`.current-release` and `.previous-release`; `deploy/rollback.sh` restores the
previous pair.

Rollback changes container images only. It does not reverse Flyway migrations
or restore database/evidence state. Review schema compatibility and use the
documented backup/restore procedure as a separate, deliberate recovery action.
Never overwrite the only recoverable database or evidence copy.

No deployment was performed as part of this guide's preparation. Current
release blockers are tracked in [`deployment-report.md`](deployment-report.md)
and [`security-audit.md`](security-audit.md).
