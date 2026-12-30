# Production release assessment

**Assessment date:** 2026-12-29<br>
**Decision:** **NO-GO — not production-ready**<br>
**Repository state reviewed:** `feat/portal-implementation`; draft PR #1 is open and unmerged.<br>
**Production target:** None supplied or available. No production URL, cloud deployment, production database, or real user accounts were accessed.

This is an evidence-based release gate, not a penetration test, legal opinion, or certification. “Not tested” does not mean “passed.” All local account and restore checks used development or synthetic data; no real OTP was sent and no actual user records were inspected or included.

**Follow-up:** The current workflow, image-scan, and deployment-control status is maintained in the [deployment report](deployment-report.md), which supersedes the older CI/image evidence below where they differ. No deployment or merge was performed.

## Executive decision

The application has useful local functionality and meaningful backend security controls, but a production release cannot be approved. Initial local Scout scans reported one **Critical** and multiple **High** findings. Follow-up local ARM64 scans show no backend Critical/High findings; frontend scans still show 21 Highs in Scout and 9 Highs in Trivy, and the zlib advisory mapping remains unresolved. No published candidate digest has been scanned. Sensitive identity evidence remains on local filesystem-backed storage without demonstrated production malware scanning, retention/deletion operations, or a production recovery exercise. The deployed service, HTTPS, cloud database, actual SMS delivery, and the complete role journeys have not been verified.

No critical or high issue is declared resolved by this assessment. Do not expose the application to public users or enable production OTP delivery until the critical/high release gates in this report and `docs/go-live-checklist.md` are closed with evidence.

## Severity definitions

- **Critical:** credible risk of severe compromise or exposure, or a release condition that makes production safety unverifiable; must be resolved before any public release.
- **High:** material security, privacy, legal, or availability risk; must be resolved before commercial launch and before collecting sensitive production data.
- **Medium:** material quality or operational gap that requires a documented owner and due date before broad launch.
- **Low:** limited impact, polish, or maintainability issue; track and resolve through normal operations.

## Worker journey

| Requested step | Result | Evidence / limitation |
|---|---|---|
| Open production website | **Not tested** | No production URL or deployed environment was available. |
| Register worker | **Local smoke-tested** | Earlier browser checks used local Compose and development OTP behavior, not a real provider or production account. |
| Verify phone | **Local development flow only** | OTP challenge/verification is implemented and backend-tested. Production SMS delivery is unconfigured and unverified. |
| Log in | **Local smoke-tested** | Role-specific sign-in was exercised locally; no production session was created. |
| Complete worker profile | **Local smoke-tested** | Profile forms were saved locally. |
| Search city/locality | **Partial local verification** | City/locality search was exercised locally; backend integration tests cover search and paging. No production or real-data search was performed. |
| Filter salary and working hours | **Backend test evidence only** | Backend filter coverage is recorded in the test report. The complete filter journey was not verified on production or in a current browser run. |
| View job details | **Not evidenced as a complete acceptance step** | Public-safe details exist in the UI and API; no production detail-page test was possible. |
| Apply for a job | **Local smoke-tested** | A local worker applied to a local published job. |
| Track application status | **Partial local smoke test** | The application appeared in the worker's application list; full status-history and every transition were not verified in a production browser. |

## Employer journey

| Requested step | Result | Evidence / limitation |
|---|---|---|
| Register employer, verify phone, log in | **Local development smoke-tested** | Local registration/sign-in used development OTP; real SMS and production accounts were not used. |
| Complete employer profile | **Local smoke-tested** | Profile fields were saved locally. |
| Submit identity verification request | **Not verified in the final browser pass** | Consent-based request and upload APIs exist and backend tests cover related behavior. No production identity document was submitted. |
| Create a job | **Local smoke-tested** | A local employer created and published a listing. |
| View applicants | **Partial local evidence** | The employer workflow reached applicant management and shortlist; complete production applicant privacy review was not performed. |
| Shortlist an applicant | **Local smoke-tested** | Shortlisting was recorded in the earlier local browser pass. |
| Accept or reject an application | **Not verified in the final browser pass** | Related server-side behavior has automated-test coverage; final UI acceptance was not completed. |
| Update job status | **Partial** | Local publication was exercised. Filled, paused/closed, removed, and other administrative state transitions were not comprehensively browser-verified. |

## Admin journey

| Requested step | Result | Evidence / limitation |
|---|---|---|
| Log in as admin | **Local session existed earlier; not a current production test** | Admin bootstrap is disabled by default; no production admin credentials were supplied or used. |
| Review verification requests; approve/reject | **Not verified in final browser pass** | Admin queue/decision APIs and backend tests exist. No real identity evidence was opened or decided. |
| Review suspicious job listings | **Partial local evidence** | Admin dashboard and a keep-listing moderation/report outcome were exercised; suspicious-listing end-to-end decisions were not fully tested. |
| Manage reported accounts | **Partial local evidence** | Report submission and report resolution were exercised locally. |
| Suspend an account | **Not verified in final browser pass** | Backend workflow/tests exist; no production account was suspended. |
| Inspect administrative audit logs | **Not verified in final browser pass** | Audit data and routes are implemented; end-to-end UI access and operational immutability were not verified. |

The prior local admin browser session expired after a backend restart, which prevented the final state-changing admin UI checks. Backend tests are not a substitute for complete role-based browser acceptance.

## Infrastructure and security assessment

| Control | Result | Evidence / limitation |
|---|---|---|
| Public HTTPS and redirect | **Not tested** | Caddy configuration validated locally, but no public hostname, certificate issuance, TLS handshake, DNS, or external network path was available. |
| Caddy routing and static assets | **Local pass** | Local Caddy served the frontend and proxied API requests; representative static files and health routes returned successfully. Production routing remains untested. |
| Spring Boot health | **Local pass** | Local health/readiness endpoints returned healthy responses. No production process was contacted. |
| MySQL connectivity | **Local/disposable pass** | Local MySQL 8.4 and a disposable ARM64 backend/MySQL test were exercised; seven Flyway migrations were applied. OCI HeatWave private DNS, TLS trust, credentials, firewall, and production schema remain unverified. |
| Database backup and restore | **Synthetic isolated test passed** | `deploy/test-backup-restore.sh` encrypted/decrypted and restored synthetic data in disposable containers and checked synthetic evidence/Caddy archives. No production backup, OCI upload/read-back, scheduled job, or production-copy restore was tested. |
| Session and CSRF security | **Local/test evidence** | Backend tests cover rotation, logout, role checks, suspension/session invalidation, and CSRF rejection. Local dev cookie was intentionally not Secure; production cookie flags are configured but were not observed over public HTTPS. Admin MFA is not implemented. |
| Environment variables/secrets | **Configuration-only checks passed** | Compose rendered with synthetic placeholders and templates contain placeholders. Production secret provisioning, rotation, least-privilege, and secret-manager controls were not exercised. |
| GitHub Actions | **Configuration changed; current checks unverified** | Earlier PR run [52389279468](https://github.com/Harsh-jha23/maid-job-portal/actions/runs/52389279468) passed on a prior feature SHA, but did not scan images or publish a main candidate. The workflow source now adds PR/main image scans and digest-bound deployment checks; it has not run on the current local changes. Hosted Testcontainers execution and artifact publication remain unverified. |
| ARM64 Docker images | **Local build/smoke pass** | Backend and frontend images built for `linux/arm64`; executable/configuration smoke checks passed under emulation. This is not a production registry pull/deploy test. |
| Image vulnerability status | **Release blocker** | Follow-up local Scout reports show frontend `0 Critical / 21 High` and backend `0 Critical / 0 High`; local Trivy reports frontend `0 Critical / 9 High` and backend `0 Critical / 0 High`. The zlib `CVE-2026-4738` mapping remains an open Critical disposition although rebuilt-image scans no longer report it. No published candidate digest exists. Resolve frontend Highs and zlib mapping, then scan exact candidate digests before release. |
| Recovery/rollback documentation | **Static/local validation only** | Procedures and scripts exist; shell syntax and isolated restore smoke test passed. Systemd/cloud installation, actual rollback, production timers, credentials, alert delivery, RPO/RTO, and operator rehearsal were not verified. |

## Privacy and trust assessment

| Topic | Assessment |
|---|---|
| Privacy policy | **Missing as a user-facing policy.** `frontend/about.html` is general product copy, not a privacy notice. A linked “terms” link points to that About page. Do not collect production personal data without approved, jurisdiction-specific disclosures. |
| Terms and conditions | **Missing as enforceable user-facing terms.** The current About page does not define eligibility, marketplace responsibilities, prohibited conduct, dispute handling, liability, or enforcement terms. |
| Consent management | **Partial implementation, insufficient policy evidence.** Registration has a required checkbox and identity verification records a purpose and consent timestamp. The verification record does not demonstrate a policy/version reference or a complete consent withdrawal/history process; the registration checkbox links to About rather than real terms/privacy documents. |
| Identity-document retention | **Not production-ready.** Upload and owner deletion controls exist, but no approved retention schedule, automated purge, rejected-request cleanup, malware scanning, production storage protection, or production restore was demonstrated. Local filesystem-backed evidence storage is a material risk. |
| User data deletion | **Incomplete.** No complete account closure/deletion workflow or verified data-subject request process was found. Evidence deletion is not equivalent to deleting an account and related records under a defined legal retention policy. |
| Residential-address privacy | **Protective controls present; residual workflow gap.** Public-safe projections omit exact addresses and integration tests assert privacy behavior. A formally approved post-hire address-sharing event with worker consent and auditable access is not demonstrated. Do not place street addresses in public job descriptions. |
| Grievances and complaints | **Basic intake/review exists; service obligations missing.** Users can submit platform complaints/reports and admins can review them. No public grievance contact, response SLA, escalation/appeal policy, or jurisdiction-specific officer/process was verified. |

## Release blockers by severity

| Severity | Finding | Required disposition |
|---|---|---|
| **Critical** | The `CVE-2026-4738` zlib mapping is unreconciled with Alpine's GDAL advisory; follow-up Scout no longer reports it on the rebuilt image. | Reconcile the scanner/package mapping using upstream evidence and retain the disposition. Then scan exact immutable candidate digests with current vulnerability data and publish evidence. No public release before clearance. |
| **High** | Identity evidence resides on local filesystem-backed storage; production encryption, malware scanning, retention/deletion, access review, and recovery are not proven. | Select and harden private evidence storage, implement scanning and lifecycle controls, define access/audit policy, and rehearse production-equivalent backup/restore without exposing real data. |
| **High** | No production URL or environment exists in the evidence; the requested user journeys and public infrastructure have not been tested end-to-end. | Provision only within confirmed OCI Always Free limits; then run the synthetic/staff acceptance plan through the public HTTPS origin and production MySQL before any public launch. |
| **High** | No approved Privacy Policy, Terms, retention schedule, complete account deletion flow, or grievance process is available. | Obtain jurisdiction-specific legal/privacy review, publish accurate policies, bind/version consent, implement deletion/retention, and provide accountable complaint handling. |
| **High** | Administrator MFA is absent despite privileged access to identity evidence and moderation. | Add and enforce MFA (or equivalent strong step-up control) for all admin accounts, including recovery and break-glass procedures, before commercial use. |
| **High** | Production SMS provider is not configured or verified. | Use provider sandbox/test numbers, verify payload, consent, delivery, failure, abuse and monitoring behavior; only then obtain explicit authorization to enable production delivery. Until then keep real OTP delivery disabled. |

## Conclusion

**Release is rejected.** Local functionality and security tests support continued pre-production work, but they do not establish production readiness. Resolve all Critical and High findings, complete manual cloud configuration and production-like acceptance, then issue a new dated assessment based on immutable release image digests and recorded test evidence.

See [remaining risks](remaining-risks.md) for tracked gaps and [go-live checklist](go-live-checklist.md) for release gates.
