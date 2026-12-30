# Security and privacy design

## Security objectives

1. Protect accounts and prevent one role from exercising another role's
   permissions.
2. Keep phone verification distinct from identity verification.
3. Prevent public disclosure of residential addresses, private contact data,
   and identity documents.
4. Protect workers, employers, and the platform from fraud, abuse, and
   unauthorized account changes.
5. Make sensitive administrative actions traceable.

## Data classification

| Classification | Examples | Default handling |
|---|---|---|
| Public | Published job title, duties, salary range, coarse city/locality/PIN, category, schedule | Return only through public-safe DTOs. No exact address or private contact. |
| Account-private | Phone number, password hash, date of birth, worker profile, employer contact details, applications | Authenticated access to the owner; narrowly scoped access for the other party when required by a workflow. |
| Restricted | Exact residential address, verification documents, OTP challenge verifier, reports, suspension reasons | Explicit authorization, minimal exposure, short-lived access where applicable, audit sensitive admin access. |
| Operational secret | Passwords, session material, OTP provider/API credentials, database credentials, storage credentials | Runtime secret management only; never commit or log. |

## Authentication and session controls

- Hash passwords with BCrypt; never store or log plaintext passwords.
- Use Spring Security server-side sessions, not browser-stored bearer tokens.
- Configure production cookies as `HttpOnly`, `Secure`, and an appropriate
  `SameSite` value.
- Rotate session identifiers after successful authentication and privilege
  changes; invalidate sessions on logout and when suspending an account.
- Bind authenticated principals to a credential version and check account
  status/version on protected requests. Password changes, recovery, suspension,
  and reinstatement advance the version, revoking previously issued sessions.
- Apply login throttling and generic failure messages to reduce credential
  enumeration.
- Require CSRF protection for state-changing requests authenticated by cookies.
  The frontend must send the CSRF token according to the final Spring Security
  configuration.
- Set session expiration/idle timeouts and re-authentication rules for sensitive
  actions.
- **Recommendation:** require MFA for admin accounts before production.

## OTP controls

- OTP is evidence of phone control only; never label it as identity verified.
- Use a cryptographically secure code generator, a short expiry, one-time
  consumption, limited attempts, and resend cooldowns.
- Rate limit by phone, IP/network, and challenge; prevent challenge flooding and
  account enumeration.
- Store a keyed verifier (for example, an HMAC using a server-held secret) with
  challenge metadata, not the usable code. A normal hash is insufficient for a
  short numeric code because its small search space is easy to brute-force.
- Keep OTP provider credentials outside source control. Avoid logging message
  bodies, OTP values, or full phone numbers.
- Bind a successful challenge to its purpose and phone, and use a
  short-lived, single-use grant when continuing registration.
- This implementation uses a five-minute OTP lifetime, a 60-second resend
  cooldown, five challenge attempts, HMAC-SHA256 with a separate server secret
  for OTP/grant storage, and phone/IP request and verification throttles.
- The development provider stores codes only in process memory and exposes them
  only in development responses. Production uses a configurable HTTPS SMS
  adapter; a vendor-specific payload/receipt implementation is still required.
- Define policy for phone-number changes and re-verification.

## Identity verification and document storage

- Ask for explicit, purpose-specific consent before uploading identity
  documents; record consent time and policy/version reference.
- Collect only the minimum evidence required by an approved verification
  policy. Do not request Aadhaar numbers or equivalent identifiers by default.
- Store uploaded files in a private bucket/container, never in the frontend
  static directory or a publicly readable bucket.
- Store only opaque object keys and necessary metadata in MySQL. Do not put
  document contents or permanent public links in API responses.
- Authorize upload, view, and deletion against the subject, request state, and
  admin role. Use short-lived access links only after an authorization decision;
  audit link issuance and successful one-use access with admin identity, reason,
  resource, and timestamp. Never write the bearer path or document bytes to the
  audit record.
- Validate size and content, distrust filename/MIME supplied by the browser,
  scan uploads for malware, and prevent active content from being served inline
  from the main application origin.
- Define encryption at rest/in transit, key access, backup protection, retention,
  deletion, rejected-request handling, and breach response before production.
- Do not let an admin's general role silently expose all documents; access must
  have an operational purpose and produce an audit event.

## Address and location privacy

- Public job search/details may include city, locality, and PIN/postal code,
  but not street address, house number, precise coordinates, or private
  household contact information.
- Keep exact employer/job address columns in separate private tables and use
  dedicated authorized queries/DTOs.
- Do not expose worker home coordinates or precise preferred-location records
  to employers.
- Decide and implement an explicit address-sharing event. Recommended minimum:
  no exact address until a defined hiring stage, with employer authorization,
  worker consent, and an audit record.
- Avoid address data in logs, analytics, URLs, exception messages, and public
  exports.

## Authorization and account lifecycle

- Deny by default; authorize each endpoint by role and each object by ownership.
- A worker can read/update their own profile and applications only. An employer
  can manage only their own jobs and applicants. Admin functions require the
  admin role and an active account.
- Admin routes are protected both by the `/api/v1/admin/**` security matcher
  and controller/service authorization. Worker/employer profile routes reject
  admin principals, and public registration exposes only worker/employer
  registration. Admin provisioning is an explicit one-time bootstrap.
- Enforce role and ownership on the backend, not through frontend visibility.
- Do not allow date-of-birth edits through the ordinary worker profile update;
  require a reviewed correction flow and re-check the adult eligibility rule.
- Use safe `404` behavior where revealing a resource's existence could leak
  information.
- Reject suspended users' sessions and protected requests; invalidate active
  sessions during suspension.
- Record who suspended/reinstated an account and why. Provide a defined review
  or appeal path before launch.
- Use explicit application/job state transitions. Never trust a status supplied
  by the browser without checking current state and actor permission.

## Reporting, moderation, and audit

- Rate-limit report creation and validate that the target exists and is
  reportable.
- Keep report content and reporter identity private to authorized case handlers.
- Require a reason/outcome for suspension, listing removal, verification
  decision, and reinstatement.
- Write admin audit events in the same logical transaction as the action where
  feasible; do not expose audit mutation endpoints.
- Audit actor, action, target, time, request ID, and minimal reason/metadata.
  Exclude credentials, OTP values, document contents, and unnecessary PII.
- Persist status-change history alongside the account, verification, report, or
  moderation action. Do not copy session tokens, evidence bytes, one-time
  access-link tokens, passwords, or OTPs into audit metadata.
- Protect audit access and define retention/export controls. High assurance
  immutability beyond application-level append-only behavior may require
  separate storage controls.

## Input and web security

- Validate fields on the frontend for usability and on the backend as the
  authority.
- Use parameterized persistence queries; do not concatenate user input into
  SQL or HTML.
- Encode untrusted text on rendering and apply a restrictive Content Security
  Policy appropriate to the static frontend.
- Limit request sizes, upload sizes, pagination sizes, and expensive search
  inputs.
- Return generic server errors; keep stack traces and internal identifiers in
  protected logs.
- Use HTTPS at the public edge and secure proxy/header configuration. Trust
  forwarded headers only from the known proxy boundary.
- Add security headers and a dependency/update process as implementation work.

## Abuse and operational protection

- Rate-limit OTP, login, registration, report, and document-upload operations.
- Monitor authentication failures, OTP send patterns, suspicious application
  activity, admin access, and provider failures without recording secrets.
- Alert on unusual admin actions and repeated verification/document access.
- Back up MySQL and private object storage with access controls and test restore
  procedures. Backups inherit the source data's sensitivity.
- Keep development, test, and production secrets/data separate; never use real
  identity documents in ordinary development or test fixtures.
- Establish incident response, data breach notification, and account recovery
  procedures before public launch.

## Security test requirements

- Worker age boundary and malformed/future date validation.
- OTP expiry, one-time use, purpose binding, attempt limits, resend limits, and
  non-disclosure in logs/responses.
- Session fixation/rotation, logout, CSRF rejection, and suspended-session
  behavior.
- Role and ownership checks for every profile, job, application, verification,
  report, address, and document endpoint.
- Public job responses never contain exact address or private contact fields.
- Document access denied to unrelated workers/employers and unauthorized admins.
- Admin decisions, suspensions, and document access create audit records.
- Admin statistics, user search/history, verification queues/history, report
  outcomes, and job moderation reject worker/employer sessions.
- Admin registration is not public. First-admin provisioning is an explicit,
  one-time production bootstrap operation with injected secrets; remove those
  secrets and disable the bootstrap immediately afterward.
- Application/job state transition and duplicate-operation tests.

## Privacy and policy decisions before launch

- Applicable privacy, labor, identity-verification, and data-retention
  obligations by operating jurisdiction.
- Approved proof types, verification purpose, consent text, appeal route, and
  retention/deletion schedule.
- Exact address sharing stage and consent behavior.
- Admin MFA, support access, and emergency break-glass process.
- Account closure and deletion behavior while preserving lawful audit evidence.
