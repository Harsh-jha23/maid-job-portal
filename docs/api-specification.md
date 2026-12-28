# REST API specification

## Conventions

- Base path: `/api/v1/`. In production, browser code uses relative paths such
  as `/api/v1/jobs`; Caddy serves the frontend and reverse proxies API paths.
- JSON request and response DTOs. Do not expose JPA entities.
- Authentication uses a server-side session cookie. Mutating requests require
  the configured CSRF token.
- Require both the correct role and ownership of the specific resource.
- API endpoint inventory is a design contract, not an implemented or tested
  API. Request fields and response schemas will be finalized with each feature.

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
| `GET /api/v1/auth/csrf` | Public or session-aware | Provide the CSRF token/bootstrap contract required by the chosen Spring Security configuration. |

The worker and employer pages may have separate registration/login screens while
using shared session infrastructure. Requested role must be checked against the
account's assigned role. Phone OTP is not an implicit login or identity
verification mechanism unless that is separately designed and approved.

## Worker endpoints

All require an active authenticated `WORKER` unless marked public.

| Method and path | Purpose |
|---|---|
| `GET /api/v1/worker/profile` | Read the current worker's private profile and verification status. |
| `PUT /api/v1/worker/profile` | Update allowed personal details and work preferences; date of birth changes require a separate reviewed process. Never allow changing account role or verification decision. |
| `GET /api/v1/worker/experiences` | List the current worker's experience records. |
| `POST /api/v1/worker/experiences` | Add an experience record. |
| `PUT /api/v1/worker/experiences/{experienceId}` | Update an owned experience record. |
| `DELETE /api/v1/worker/experiences/{experienceId}` | Remove an owned experience record subject to retention rules. |
| `GET /api/v1/work-categories` | List active categories. |
| `GET /api/v1/jobs` | Public published-job search; supports `city`, `locality`, `postalCode`, salary bounds, `category`, `hours`, `accommodation`, `page`, and `size`. Returns coarse location only. |
| `GET /api/v1/jobs/{jobId}` | Read a published job's public-safe details. |
| `POST /api/v1/jobs/{jobId}/applications` | Apply to a published, unexpired job; one application per worker/job. |
| `GET /api/v1/worker/applications` | List the current worker's applications and statuses. |
| `GET /api/v1/worker/applications/{applicationId}` | Read an owned application. |
| `POST /api/v1/worker/applications/{applicationId}/withdrawal` | Request withdrawal if allowed by the application state policy. |
| `GET /api/v1/worker/saved-jobs` | List the worker's saved jobs. |
| `PUT /api/v1/worker/saved-jobs/{jobId}` | Save a published job. |
| `DELETE /api/v1/worker/saved-jobs/{jobId}` | Unsave a job. |
| `POST /api/v1/worker/verification-requests` | Submit a consented identity-verification request. |
| `GET /api/v1/worker/verification-requests` | View the worker's own verification request statuses. |
| `POST /api/v1/worker/verification-requests/{requestId}/documents` | Upload an approved document to the worker's own open request through a protected private-storage flow. |

## Employer endpoints

All require an active authenticated `EMPLOYER`.

| Method and path | Purpose |
|---|---|
| `GET /api/v1/employer/profile` | Read the current employer's profile; private address fields are not returned by default. |
| `PUT /api/v1/employer/profile` | Update the employer's profile, excluding the separately managed residential address. |
| `GET /api/v1/employer/private-address` | Read the current employer's own residential address. |
| `PUT /api/v1/employer/private-address` | Create or update the current employer's restricted residential address. |
| `POST /api/v1/employer/verification-requests` | Submit an identity-verification request with consent. |
| `GET /api/v1/employer/verification-requests` | View own verification status. |
| `POST /api/v1/employer/verification-requests/{requestId}/documents` | Upload an approved document to the employer's own open request through a protected private-storage flow. |
| `POST /api/v1/employer/jobs` | Create a draft or publish a job according to validation/moderation rules. |
| `GET /api/v1/employer/jobs` | List only the current employer's jobs, including active/expired status. |
| `GET /api/v1/employer/jobs/{jobId}` | Read an owned job and its private details. |
| `PUT /api/v1/employer/jobs/{jobId}` | Update an owned job; enforce state and re-moderation policy. |
| `POST /api/v1/employer/jobs/{jobId}/publication` | Publish an eligible job. |
| `POST /api/v1/employer/jobs/{jobId}/closure` | Close an owned job. |
| `GET /api/v1/employer/jobs/{jobId}/applications` | List applicants for an owned job; return only necessary worker details. |
| `PATCH /api/v1/employer/jobs/{jobId}/applications/{applicationId}` | Shortlist, accept, or reject an applicant subject to state and ownership checks. |

Exact residential address disclosure is deliberately not included as a
general-purpose endpoint. Add a narrowly authorized sharing endpoint only
after the sharing stage, consent, and audit policy are agreed.

Verification-document uploads use a bounded multipart upload contract rather
than JSON. The API validates the request owner, verification state, file size,
and file content before placing the file in private storage; it never writes
the upload into the static frontend directory.

## Reporting endpoints

| Method and path | Access | Purpose |
|---|---|---|
| `POST /api/v1/reports` | Authenticated worker/employer | Report a job or account with a category and description. |
| `GET /api/v1/admin/reports` | Admin | Search/filter reports by status and assignment. |
| `GET /api/v1/admin/reports/{reportId}` | Admin | Read a report and relevant case data. |
| `PATCH /api/v1/admin/reports/{reportId}` | Admin | Assign, investigate, resolve, or dismiss with an outcome. |

Reporter identity and report content are private case data; do not expose them
to the reported party by default.

## Admin endpoints

All require authenticated `ADMIN` role and an active admin account. Every
mutation must produce an audit event.

| Method and path | Purpose |
|---|---|
| `GET /api/v1/admin/users` | Search accounts by safe administrative filters. |
| `GET /api/v1/admin/users/{userId}` | Read an account and relevant moderation state. |
| `POST /api/v1/admin/users/{userId}/suspension` | Suspend with a required reason. |
| `POST /api/v1/admin/users/{userId}/reinstatement` | Reinstate with a required reason and audit record. |
| `GET /api/v1/admin/verification-requests` | Review queue with status filters. |
| `GET /api/v1/admin/verification-requests/{requestId}` | Read request and authorized private document metadata. |
| `POST /api/v1/admin/verification-requests/{requestId}/decision` | Approve or reject with a decision reason/code. |
| `POST /api/v1/admin/verification-documents/{documentId}/access` | Request a short-lived authorized document view/download; log access. |
| `GET /api/v1/admin/jobs` | Search and moderate listings. |
| `POST /api/v1/admin/jobs/{jobId}/moderation` | Approve, remove, or otherwise moderate a listing with reason. |
| `GET /api/v1/admin/audit-logs` | Search audit records; read-only. |
| `GET /api/v1/admin/statistics` | Read aggregate platform statistics with privacy-conscious aggregation. |

## Authorization summary

| Resource/action | Public | Worker | Employer | Admin |
|---|---:|---:|---:|---:|
| Published job search/details, coarse fields | Yes | Yes | Yes | Yes |
| Create application/save job | No | Own account | No | No |
| Read worker's own applications/profile | No | Own account | No | Limited admin need |
| Manage employer's own jobs/applicants | No | No | Own account/resources | Limited admin need |
| Verification documents | No | Own request as policy allows | Own request as policy allows | Explicit case authorization |
| Suspend accounts/moderate/report cases | No | No | No | Yes, audited |

“Admin” is not a blanket reason to view all private data. Document and address
access must be scoped to an authorized operational task and audited.

## Open API decisions

- Final pagination, sorting, and filtering syntax.
- Whether public job search requires authentication or phone verification.
- Whether OTP supports registration only or also passwordless sign-in.
- Application withdrawal and competing-acceptance policy.
- Address-sharing workflow and worker consent.
- Upload limits, accepted verification document types, and retention.
- Whether job publication is immediate, queued for moderation, or risk-based.
