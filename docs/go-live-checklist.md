# Go-live checklist

**Decision rule:** A checked box requires linked, dated evidence. Unknown or “works on my machine” is not a pass. Do not launch while any Critical or High item is open.

## Release gate

- [ ] **Critical — Image vulnerabilities:** Scan the exact immutable frontend/backend release digests with current vulnerability data; triage every finding; resolve or formally evidence non-applicability for every Critical/High; attach report/SBOM and approval.
- [ ] **High — Production acceptance:** Run the full worker, employer, and admin acceptance matrices below through the actual public HTTPS origin using synthetic/staff accounts only; verify persistence and state changes against the intended production database.
- [ ] **High — Evidence protection:** Approve and deploy private evidence storage, malware scanning/quarantine, encryption and key custody, least-privilege access, audit, retention/deletion, and isolated recovery.
- [ ] **High — Privacy/legal:** Publish approved Privacy Policy and Terms; correct registration links; document purposes, data sharing, data subject requests, retention, lawful holds, complaint contacts, and applicable jurisdictional obligations.
- [ ] **High — Admin security:** Enforce MFA/step-up for every administrator and test recovery/break-glass controls. Verify privileged actions are audited.
- [ ] **High — Data lifecycle:** Implement and test account closure/deletion, consent history/versioning and withdrawal, evidence/OTP/report cleanup, and backup expiry in line with approved retention.
- [ ] **High — Production OTP:** Keep real SMS disabled until the chosen provider is verified using sandbox/test numbers, delivery and failure paths, abuse controls, monitoring, privacy disclosures, and credential rotation. Enable real delivery only after explicit release-owner approval.
- [ ] **High — Cloud budget/safety:** Confirm OCI Always Free eligibility, current capacity and quota before creating resources. Use only eligible resources. If unavailable, stop; do not enable paid services or accept charges.
- [ ] **High — HTTPS and perimeter:** Verify DNS, trusted TLS certificate/hostname/renewal, HTTP-to-HTTPS redirect, Caddy static/API routing, headers, firewall/NSG, SSH restrictions, and that MySQL/backend ports are not public.
- [ ] **High — Database:** Verify private HeatWave connectivity, CA/truststore and hostname validation, migration result, least-privilege runtime/backup users, and health/readiness from the deployed backend.
- [ ] **High — GitHub Actions:** Confirm PR checks and integration tests pass; verify PR ARM64 image scans and fail-closed Trivy scans of the exact published `main` candidate digests; retain the run manifest, reports, SBOMs, and provenance; protect `main`; require the protected production environment and review approval.
- [ ] **High — Recovery and operations:** Configure encrypted offsite backups, remote read-back/checksum, timers, alert delivery, age-key custody, and operator access. Complete isolated production-copy restore and rollback rehearsal. Record achieved recovery point/time.
- [ ] **High — Support and grievances:** Publish monitored support/grievance contact, ownership, triage and safety escalation SLA, appeal path, and incident/privacy response contacts.

## Worker acceptance — synthetic/staff accounts only

- [ ] Open the public production site; verify certificate, redirects, privacy/terms links and accessibility basics.
- [ ] Register using a controlled test phone and approved provider test route; confirm OTP delivery, expiry, attempt limits and non-disclosure in logs. Do not use a real user's number.
- [ ] Verify phone, sign in/out, password recovery, session rotation, CSRF, timeout and secure cookie flags.
- [ ] Complete profile; verify consent capture, visibility choices, and no private fields in public/opposite-role projections.
- [ ] Search by city/locality; verify salary and working-hours filters with known synthetic fixtures.
- [ ] Open job details; confirm public display has coarse location only and no exact address/contact data.
- [ ] Apply; verify duplicate/closed-job handling, employer visibility boundaries, status timeline, and worker status tracking.

## Employer acceptance — synthetic/staff accounts only

- [ ] Register, verify with the provider's approved test route, sign in, and complete employer profile.
- [ ] Verify private employer address is owner/admin-only and not in public/search/job DTOs.
- [ ] Submit consented identity verification using synthetic/non-sensitive test evidence only; verify upload validation, storage isolation, delete/retention and access audit. Never use real identity documents for routine tests.
- [ ] Create/publish a synthetic job; verify required moderation, salary/hours/location filters, edit and close/filled behavior.
- [ ] View applicants; confirm only authorized employer sees the appropriate minimum worker data.
- [ ] Shortlist, accept, reject, and verify worker-visible status history and all invalid transition handling.

## Admin acceptance — synthetic/staff accounts only

- [ ] Sign in with enforced MFA; test recovery and role denial for non-admin users.
- [ ] Review verification request, issue purpose-limited evidence access, approve/reject with reason, and verify audit history and user-visible result.
- [ ] Review suspicious listing; keep/remove with reason and verify public/search behavior.
- [ ] Review report/complaint queue; resolve/escalate with reason and confirm reporter privacy and response process.
- [ ] Suspend/reinstate a synthetic account; verify session revocation, reason/history, last-admin safeguards and appeal/support route.
- [ ] Inspect administrative audit records; verify read authorization, minimal PII and protected/retained log handling.

## Infrastructure and operations evidence

- [ ] Public HTTPS and renewal; Caddy route/static asset/API smoke; no duplicate/conflicting security headers.
- [ ] Spring Boot readiness includes database; liveness does not leak sensitive details.
- [ ] Production MySQL private endpoint, TLS identity validation, credentials and migrations confirmed.
- [ ] Environment variables come from approved secret custody; no populated `.env`, private keys, provider credentials or personal data in Git/CI artifacts.
- [ ] Restore test uses an isolated target and synthetic or approved restricted backup copy; verify evidence artifacts, database, checksum, versions and cleanup.
- [ ] Backup timer, offsite upload/read-back, retention, alert delivery, disk capacity and age-key recovery verified.
- [ ] Rollback to the prior immutable backend/frontend digest pair rehearsed without overwriting the only database or losing evidence; document operator and outcome.
- [ ] Monitoring, incident response, access reviews, patch cadence, support/grievance ownership and cost/quota alerts are active.

## Commercial launch upgrades

- [ ] Independent security review/penetration test and remediation sign-off.
- [ ] Current dependency/image scanning, SBOM, patch SLA, artifact provenance and branch/release protection.
- [ ] Admin MFA, access review, key rotation, incident exercises and production audit protection.
- [ ] Legal-approved privacy/terms, consent/version history, data lifecycle, address-sharing rules and grievance process for every operating jurisdiction.
- [ ] Robust private evidence object storage, malware scanning, retention/deletion automation, backup protection and tested recovery objectives.
- [ ] Accessibility, mobile usability, performance/load/soak tests and monitored service-level objectives.
- [ ] Support staffing, user safety escalation, complaint/appeal handling, provider support and operational on-call coverage.

**Release approval:**<br>
Release owner: ____________________<br>
Security/privacy approver: ____________________<br>
Operations approver: ____________________<br>
Approved immutable image digests: ____________________<br>
Approval date: ____________________
