# REST API specification

## Conventions

- Base path: `/api/v1/`. In production, browser code uses relative paths such
  as `/api/v1/jobs`; Caddy serves the frontend and reverse proxies API paths.
- JSON request and response DTOs. Do not expose JPA entities.
- Authentication uses a server-side session cookie. Mutating requests require
  the configured CSRF token.
- Require both the correct role and ownership of the specific resource.
- Authentication, worker/employer profiles, phone and identity verification,
  job posting/search, application lifecycle, saved jobs, reporting, verification
  review, account administration, job moderation, statistics, and audit history
  are implemented.

### Response and error shape

Successful reads return resource DTOs; successful creates return `201 Created`
and a resource reference; updates return `200 OK` or `204 No Content` according
to the endpoint. Validation errors should identify invalid fields without
echoing secrets.

Recommended error envelope:

```json
{
  "code": "VALIDATION_FAILED",
  "message": "The request contains invalid fields.",
  "fieldErrors": [
    { "field": "preferredSalaryMin", "code": "MUST_NOT_EXCEED_MAX" }
  ],
  "requestId": "opaque-correlation-id"
}
```

Use appropriate HTTP statuses: `400` invalid input, `401` unauthenticated,
`403` forbidden, `404` missing or intentionally undisclosed resource,
`409` state/duplicate conflict, `429` rate limit, and `500` generic server
failure. Never return stack traces, credentials, OTP values, document contents,
or private fields in errors.

## Authentication and registration

| Method and path | Access | Purpose |
|---|---|---|
| `POST /api/v1/auth/otp-challenges` | Public, rate-limited | Request a phone OTP challenge for an allowed purpose. |
| `POST /api/v1/auth/otp-challenges/{challengeId}/verify` | Public, rate-limited | Verify an OTP once; returns a short-lived, single-use verification grant, not an identity-verification result. |
| `POST /api/v1/auth/worker-registrations` | Public, rate-limited | Create a worker account/profile using a valid phone-verification grant; enforce age >= 18 on the server. |
| `POST /api/v1/auth/employer-registrations` | Public, rate-limited | Create an employer account/profile using a valid phone-verification grant. |
| `POST /api/v1/auth/sessions` | Public, rate-limited | Authenticate phone/password and establish server-side session; reject suspended accounts. |
| `GET /api/v1/auth/session` | Authenticated | Return the current user's safe account summary and role(s). |
| `DELETE /api/v1/auth/session` | Authenticated + CSRF | End the server-side session. |
| `PUT /api/v1/auth/password` | Authenticated + CSRF | Change password after checking the current password; invalidate sessions through credential-version revocation. |
| `POST /api/v1/auth/password-recovery` | Public + CSRF, rate-limited | Change a password using a single-use `PASSWORD_RECOVERY` OTP grant; invalidate previous sessions. |
| `GET /api/v1/auth/csrf` | Public or session-aware | Provide the CSRF token/bootstrap contract required by the chosen Spring Security configuration. |

The worker and employer pages may have separate registration/login screens while
using shared session infrastructure. Requested role must be checked against the
account's assigned role. Phone OTP is not an implicit login or identity
verification mechanism unless that is separately designed and approved.

The current request contract uses `phoneNumber` and enum purposes
`WORKER_REGISTRATION`, `EMPLOYER_REGISTRATION`, `PASSWORD_RECOVERY`, and
authenticated `PHONE_VERIFICATION`.
Challenge responses contain an opaque challenge ID and expiry/cooldown times.
Only the `dev` profile may include a `developmentCode`; production responses
never disclose an OTP. Verification returns an opaque grant that is bound to the
verified phone and purpose, stored as a keyed hash, expires after ten minutes,
and can be consumed only once.

Worker registration accepts `phoneNumber`, `password`,
`phoneVerificationGrant`, `fullName`, `dateOfBirth`, `city`, `locality`, and
optional pay preferences/skills. Employer registration accepts
`phoneNumber`, `password`, `phoneVerificationGrant`, `displayName`, optional
`description`, `city`, and `locality`. Public registration cannot create an
administrator.

Before any state-changing request, fetch `GET /api/v1/auth/csrf` and send its
`token` value in the `X-CSRF-TOKEN` header. The browser must use same-origin
credentials. Fetch a fresh token after login/logout or password updates because
those operations rotate or invalidate session security state.

## Worker endpoints

All require an active authenticated `WORKER` unless marked public.

| Method and path | Purpose |
|---|---|
| `GET /api/v1/worker/profile` | Read the signed-in worker's private profile, verified phone state, completion percentage, and identity status. |
| `POST /api/v1/worker/profile` | Create a profile for an account that does not yet have one. Registration normally creates it; duplicate creation returns `409`. |
| `PUT /api/v1/worker/profile` | Update the owner's personal, location, work, pay, preference, visibility, and optional gender fields. Date of birth is age-validated. The phone number and verification decisions cannot be edited here. |
| `GET /api/v1/worker/profile/photo` | Read the owner's private profile photo. |
| `PUT /api/v1/worker/profile/photo` | Replace the owner's JPEG/PNG photo (maximum 2 MB). |
| `DELETE /api/v1/worker/profile/photo` | Delete the owner's profile photo. |
| `GET /api/v1/public/profiles/workers/{profileId}` | Employer-only safe projection, available only when the worker opts into employer visibility. It omits phone, full date of birth, PIN, and gender. |
| `GET /api/v1/public/profiles/workers/{profileId}/photo` | Employer-only photo access for an opted-in, active worker profile. |
| `POST /api/v1/identity-verifications` | Submit a consented identity-verification request. |
| `GET /api/v1/identity-verifications` | View the signed-in worker's own identity request statuses. |
| `POST /api/v1/identity-verifications/{requestId}/evidence` | Upload PDF/JPEG/PNG evidence (maximum 5 MB) to an owned pending request. |
| `DELETE /api/v1/identity-verifications/{requestId}/evidence/{evidenceId}` | Delete the owner's uploaded evidence and invalidate its outstanding access grants. |

## Employer endpoints

All require an active authenticated `EMPLOYER`.

| Method and path | Purpose |
|---|---|
| `GET /api/v1/employer/profile` | Read the signed-in employer's profile, including their own residential address. This is not a public profile response. |
| `POST /api/v1/employer/profile` | Create an employer profile for an account that does not have one. Registration normally creates it; duplicate creation returns `409`. |
| `PUT /api/v1/employer/profile` | Update the owner's contact, email, address, location, property type, and visibility. |
| `GET /api/v1/public/profiles/employers/{profileId}` | Worker-only safe projection when the employer chooses `PUBLIC`; omits residential address, phone, email, and PIN. |
| `POST /api/v1/identity-verifications` | Submit a consented identity-verification request. |
| `GET /api/v1/identity-verifications` | View the signed-in employer's own identity request statuses. |
| `POST /api/v1/identity-verifications/{requestId}/evidence` | Upload PDF/JPEG/PNG evidence (maximum 5 MB) to an owned pending request. |
| `DELETE /api/v1/identity-verifications/{requestId}/evidence/{evidenceId}` | Delete the owner's uploaded evidence and invalidate its outstanding access grants. |

Exact residential address is returned only by the authenticated owner profile
endpoint and the admin profile-review endpoint. It is not present in the
worker/employer public projections, job listings, or public-facing APIs.

Phone verification is independent of identity review:

| Method and path | Purpose |
|---|---|
| `POST /api/v1/phone-verification/challenges` | Authenticated worker/employer requests an OTP for their own account phone. |
| `POST /api/v1/phone-verification/challenges/{challengeId}/verify` | Confirm the OTP; the one-time grant is consumed server-side and is never returned to the browser. |

Evidence uses bounded multipart upload. The API checks ownership, pending
request state, size, and file signature. Files are stored outside static
content behind `PrivateEvidenceStorage`; the local implementation applies
owner-only POSIX permissions or filesystem ACLs. Admins list pending requests
at `GET /api/v1/admin/verification-requests`, inspect metadata at
`GET /api/v1/admin/verification-requests/{requestId}/evidence`, and decide with
`POST /api/v1/admin/verification-requests/{requestId}/decision` using
`{"status":"VERIFIED"|"REJECTED","reason":"..."}`. Opening a document requires
a reason via `POST /api/v1/admin/verification-requests/evidence/{evidenceId}/access-link`.
That returns a two-minute, single-use bearer path at
`GET /api/v1/private-files/{token}`; the response is attachment-only,
`no-store`, and `nosniff`. Treat the path as a secret and do not log or share it.

## Job posting, search, and applications

| Method and path | Access | Purpose |
|---|---|---|
| `GET /api/v1/jobs` | Public | Search active, unexpired jobs from active employers. Supports city, locality, PIN, category, overlapping salary range, payment frequency, daily-hours bounds, accommodation, food, title/description search, `NEWEST`/`RELEVANCE` sort, and pagination (maximum page size 50). |
| `GET /api/v1/jobs/{jobId}` | Public | Read complete public listing details. Does not include employer private profile fields. |
| `POST /api/v1/employer/jobs` | Employer + CSRF | Create a fully validated draft. |
| `GET /api/v1/employer/jobs` | Employer | List the employer's own jobs, optionally filtered by status; `EXPIRED` is computed from its expiry timestamp. |
| `GET /api/v1/employer/jobs/{jobId}` | Owner employer | Read an owned posting for editing. |
| `PUT /api/v1/employer/jobs/{jobId}` | Owner employer + CSRF | Edit an owned draft, active, paused, or expired posting. Filled and archived jobs are immutable. |
| `POST /api/v1/employer/jobs/{jobId}/publication` | Owner employer + CSRF | Publish or reopen; suspended accounts cannot publish. Reopening renews the 30-day listing window. |
| `POST /api/v1/employer/jobs/{jobId}/status` | Owner employer + CSRF | Pause an active listing or mark an active/paused listing filled. |
| `DELETE /api/v1/employer/jobs/{jobId}` | Owner employer + CSRF | Archive without physically deleting the posting. |
| `GET /api/v1/employer/jobs/{jobId}/applications` | Owner employer | View applicants for that employer's own job; phone numbers are not returned. |
| `GET /api/v1/employer/jobs/{jobId}/applications/{applicationId}` | Owner employer | Read an applicant's work profile, experience, skills, coarse verification status, and application timeline. Excludes contact data, birth date, exact address, and evidence. |
| `PATCH /api/v1/employer/jobs/{jobId}/applications/{applicationId}` | Owner employer + CSRF | Shortlist, accept, or reject with an optional audited note. |
| `POST /api/v1/jobs/{jobId}/applications` | Worker + CSRF | Submit one application to an open job; duplicate applications conflict even after withdrawal. |
| `GET /api/v1/worker/applications` | Worker | List the signed-in worker's applications and current status. |
| `GET /api/v1/worker/applications/{applicationId}` | Applicant worker | Read application/job details and the complete status timeline. |
| `POST /api/v1/worker/applications/{applicationId}/withdraw` | Applicant worker + CSRF | Withdraw a pending or shortlisted application. |
| `GET /api/v1/worker/saved-jobs` | Worker | List saved jobs that remain open. |
| `PUT /api/v1/worker/saved-jobs/{jobId}` | Worker + CSRF | Save an open job (idempotent). |
| `DELETE /api/v1/worker/saved-jobs/{jobId}` | Worker + CSRF | Remove a saved job (idempotent). |

Application status starts at `PENDING`. Employers can transition `PENDING` to
`SHORTLISTED`, `ACCEPTED`, or `REJECTED`; `SHORTLISTED` can transition to
`ACCEPTED` or `REJECTED`. Workers can withdraw while `PENDING` or
`SHORTLISTED`. Accepted, rejected, and withdrawn applications are terminal.
Every transition records its previous/new status, actor, role, timestamp, and
optional note in `job_application_status_history`. Accepting enough workers to
fill the posting's vacancy count marks that job `FILLED`. Withdrawn applications
keep their unique worker/job pair, so the same worker cannot reapply.

Job writes require title/category, complete description, detailed duties,
coarse location, 6-digit PIN, valid salary range and daily/weekly/monthly
frequency, same-day start/end time, consistent working/rest days, benefits,
vacancies, experience requirements, and a non-past preferred joining date.
Duplicate employer/title/city/locality draft or open listings are rejected.
Expired, paused, filled, and archived listings are never included in public
search or public detail responses.

The browser serializes filters as URL query parameters in `assets/js/api.js`.
The backend validates and normalizes them, then Spring Data JPA applies the
filters and page limit in a MySQL query using location, category, status/expiry,
salary, frequency, and working-hours indexes. The API returns a page envelope;
the browser renders the current page and uses its total-page metadata for
navigation. `RELEVANCE` prioritizes exact city, locality, and PIN matches, then
uses newest-first ordering.

## Reporting endpoints

| Method and path | Access | Purpose |
|---|---|---|
| `POST /api/v1/reports` | Worker or employer + CSRF | Report one job, one user, or submit a general `COMPLAINT` with a category and description. |
| `GET /api/v1/reports/mine` | Worker or employer | Track reports created by the signed-in user. |
| `GET /api/v1/admin/reports` | Admin | Review reports and complaints; reporter identity is omitted from the response. |
| `POST /api/v1/admin/reports/{reportId}/decision` | Admin + CSRF | Move an open report to `IN_REVIEW`, or resolve/dismiss it with a required reason. |

Report targets must reference an existing job or non-admin account, or neither
for a general `COMPLAINT`. A report cannot identify both target types. Report
content remains private case data and is not exposed to the reported party.

## Admin endpoints

All require authenticated `ADMIN` role and an active admin account. Every
mutation must produce an audit event.

| Method and path | Purpose |
|---|---|
| `GET /api/v1/admin/statistics` | Read total workers/employers/jobs and live open, filled, application, verification, suspension, and report counts. |
| `GET /api/v1/admin/users` | Search workers/employers by name or phone, with role/status filters and pagination. Phone numbers are masked. |
| `GET /api/v1/admin/users/{userId}` | Read safe account summary. |
| `GET /api/v1/admin/users/{userId}/history` | Review account creation, status changes, actor, reasons, and admin actions. |
| `POST /api/v1/admin/users/{userId}/suspension` | Suspend with a required reason. |
| `POST /api/v1/admin/users/{userId}/reinstatement` | Reinstate with a required reason and audit record. |
| `GET /api/v1/admin/profiles/workers/{userId}` | Review a worker profile. |
| `GET /api/v1/admin/profiles/employers/{userId}` | Review an employer profile, including restricted address data for this authorized route. |
| `GET /api/v1/admin/verification-requests?role=WORKER\|EMPLOYER` | List pending identity-review requests by role with pagination. |
| `GET /api/v1/admin/verification-requests/history/{userId}` | Review prior verification statuses, reviewer identity, timestamps, and reasons. |
| `GET /api/v1/admin/verification-requests/{requestId}/evidence` | Read private evidence metadata only. |
| `POST /api/v1/admin/verification-requests/{requestId}/decision` | Verify or reject with a required reason. |
| `POST /api/v1/admin/verification-requests/evidence/{evidenceId}/access-link` | Issue a reason-recorded, short-lived, single-use evidence link. |
| `GET /api/v1/admin/jobs?queue=needs-review\|all\|removed` | List reported, all, or removed job listings. |
| `POST /api/v1/admin/jobs/{jobId}/moderation` | Keep or remove a listing; optionally suspend its employer. Requires a reason. |
| `GET /api/v1/admin/jobs/{jobId}/moderation-history` | Read moderation decisions and audit metadata. |
| `GET /api/v1/admin/audit?resourceType=...&resourceId=...` | Read administrative audit entries for a resource. |

Removed listings use the `REMOVED` state and cannot be reopened by their
employer. Every verification decision and evidence-link issuance/open, account
suspension/reactivation, report outcome, and job-moderation decision records the
admin ID, action, reason, target, and timestamp. Audit records do not contain
passwords, OTPs, session tokens, access-link tokens, or document bytes.

## Authorization summary

| Resource/action | Public | Worker | Employer | Admin |
|---|---:|---:|---:|---:|
| Published job search/details, coarse fields | Yes | Yes | Yes | Yes |
| Create application/save job | No | Apply to open jobs | No | No |
| Read worker's own profile | No | Own account | Safe projection when visible | Admin review |
| Read employer's own profile | No | Safe projection when public | Own account | Admin review |
| Verification documents | No | Own request as policy allows | Own request as policy allows | Explicit case authorization |
| Suspend accounts/moderate/report cases | No | No | No | Yes, audited |

“Admin” is not a blanket reason to view all private data. Document and address
access must be scoped to an authorized operational task and audited.

## Remaining API decisions

- Whether OTP supports passwordless sign-in.
- Address-sharing workflow and worker consent.
- Verification evidence retention and resubmission/appeal policy.
- Whether a moderation queue should be added before or alongside immediate job publication.
