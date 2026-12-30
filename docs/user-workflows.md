# User workflows

These workflows describe implemented authentication, application, reporting,
moderation, and verification behavior. Rules explicitly marked as open must be
confirmed before their related feature is extended.

## Worker registration, phone OTP, and profile

```mermaid
sequenceDiagram
    actor Worker
    participant UI as Worker frontend
    participant API as Spring Boot API
    participant OTP as OTP provider
    participant DB as MySQL

    Worker->>UI: Enter phone and request code
    UI->>API: POST /api/v1/auth/otp-challenges
    API->>DB: Store challenge hash, purpose, expiry, limits
    API->>OTP: Deliver OTP
    OTP-->>Worker: OTP message
    Worker->>UI: Enter OTP, name, date of birth, password
    UI->>API: Verify challenge
    API->>DB: Check hash, expiry, attempts; consume once
    API-->>UI: Short-lived phone verification grant
    UI->>API: POST /api/v1/auth/worker-registrations
    API->>API: Validate grant and age >= 18
    API->>DB: Create user, WORKER role, worker profile
    API-->>UI: Registration result
```

Phone OTP verification establishes control of a number only. It does not
approve identity verification. If the date of birth makes the applicant under
18, the backend rejects registration even if the browser did not.

## Profile management and privacy

Worker and employer profiles are created during registration and can be read
and updated only by the authenticated owner. A profile can be created through
`POST /api/v1/{worker|employer}/profile` only when it does not already exist.
Worker profile fields include current location, work categories, skills,
languages, work preferences, and visibility. Gender is optional. Employers can
edit exact residential address information on their owner-only endpoint.

The API returns a profile completion percentage. Exact phone, date of birth,
PIN codes, employer email, and residential address are not included in the
opposite-role profile projections. Workers choose `PRIVATE` or
`VISIBLE_TO_EMPLOYERS`; employers choose `PRIVATE` or `PUBLIC`. A private
profile is not returned by the opposite-role profile routes.

An optional worker photo is uploaded through a private storage adapter and is
served only to the owner or an authorized employer when the worker opted into
visibility. It is not stored under static frontend content.

## Sign-in, logout, and password recovery

```mermaid
sequenceDiagram
    actor User
    participant UI as Frontend
    participant API as Spring Boot API
    participant DB as MySQL

    UI->>API: GET /api/v1/auth/csrf
    API-->>UI: CSRF token
    User->>UI: Enter phone, password, and expected role
    UI->>API: POST /api/v1/auth/sessions + X-CSRF-TOKEN
    API->>DB: Verify password, role, active status, and throttles
    API-->>UI: Safe session summary + HttpOnly session cookie
    UI->>API: GET /api/v1/auth/session with cookie
    API-->>UI: Current account summary
    User->>UI: Sign out
    UI->>API: DELETE /api/v1/auth/session + X-CSRF-TOKEN
    API-->>UI: Invalidate server-side session
```

Role-specific sign-in screens submit the expected role, and the API compares
it to the account role before establishing a session. The browser never stores
a password, OTP, or bearer token. Login failures use a generic message, and
password changes, recovery, suspension, or reinstatement revoke old sessions
through the account credential version.

Password recovery requests an OTP with purpose `PASSWORD_RECOVERY`, verifies it
to obtain a short-lived single-use grant, and submits that grant with the new
password. Recovery does not sign the user in automatically. Public response
text does not reveal whether the phone number belongs to an active account.

## Employer registration and job posting

```mermaid
flowchart TD
    A[Employer enters phone and registration details] --> B[OTP challenge sent]
    B --> C{Phone challenge valid?}
    C -- No --> D[Show retry/error with rate limits]
    C -- Yes --> E[Create employer account and profile]
    E --> F[Optionally submit consent-based identity request]
    E --> G[Create job with duties, pay, schedule, benefits, coarse location]
    G --> H{Job fields valid and policy allows publication?}
    H -- No --> I[Save draft or return field errors]
    H -- Yes --> J[Publish or queue for moderation]
    J --> K[Job appears in search with coarse location only]
```

Whether all new jobs require moderation or only flagged jobs is an open policy
decision. Exact residential address is not included in public job details.

## Worker job discovery and application

```mermaid
flowchart TD
    A[Worker searches city/locality/PIN] --> B[API returns published, unexpired jobs]
    B --> C[Worker filters salary/category/hours/accommodation]
    C --> D[Worker reads public-safe job details]
    D --> E{Worker chooses action}
    E -- Save --> F[Create unique saved-job relation]
    E -- Apply --> G{Account active and eligible?}
    G -- No --> H[Return safe authorization/state error]
    G -- Yes --> I{Already applied?}
    I -- Yes --> J[Return existing application/conflict]
    I -- No --> K[Create PENDING application and audit event]
    K --> L[Employer manages applicant]
    L --> M[Worker sees status and history in own application list]
```

Only the employer that owns the job can see its applicant list and scoped worker
profile. The profile projection includes relevant work history, skills, and
identity-verification state, but excludes phone, exact address, birth date, and
identity evidence. Workers can see and withdraw only their own applications,
save/remove open jobs, and inspect their status timeline. A worker/job pair is
unique permanently, even after withdrawal.

## Application state

```mermaid
stateDiagram-v2
    [*] --> PENDING
    PENDING --> SHORTLISTED: employer shortlists
    PENDING --> ACCEPTED: employer accepts
    PENDING --> REJECTED: employer rejects
    PENDING --> WITHDRAWN: worker withdraws
    SHORTLISTED --> ACCEPTED: employer accepts
    SHORTLISTED --> REJECTED: employer rejects
    SHORTLISTED --> WITHDRAWN: worker withdraws
    ACCEPTED --> [*]
    REJECTED --> [*]
    WITHDRAWN --> [*]
```

Each transition is persisted in an append-only history row with actor, role,
timestamp, and optional note. Accepting enough workers to meet the vacancy count
marks the job filled; this prevents further applications. Terminal statuses
cannot be changed, and attempts to reuse a withdrawn application conflict.

## Identity verification

1. Worker or employer reads the purpose and privacy notice.
2. The user explicitly consents and submits a verification request.
3. The user uploads only an approved document type through a protected upload
   process.
4. The API accepts only PDF, JPEG, or PNG files up to 5 MB, checks their
   signatures, and stores them outside static content; MySQL records an opaque
   key and minimal metadata.
5. An authorized admin records a purpose before issuing a two-minute,
   single-use access link. The grant stores the admin identity, reason, expiry,
   and consumption time.
6. The admin approves or rejects with a reason/code; the user sees the status.
7. Users can delete their own evidence, which removes the private object and
   invalidates outstanding grants. A deployment retention schedule still needs
   to be finalized.

OTP completion never skips these steps and does not change the identity
verification decision.

## Reporting, moderation, and suspension

```mermaid
flowchart TD
    R[Worker or employer reports a job/user or submits a complaint] --> V[Validate target and input]
    V --> Q[Create private report case]
    Q --> A[Admin reviews case]
    A --> D{Outcome}
    D -- No violation --> C[Resolve or dismiss with reason and audit event]
    D -- Listing violation --> M[Keep or remove job with moderation history]
    D -- Account risk --> S[Suspend account with reason and status/audit history]
    M --> C
    S --> C
    C --> N[Notify affected party only under approved disclosure policy]
```

Suspension blocks protected actions but preserves case and audit information
according to the retention policy. The reported user must not automatically
receive the reporter's identity.

Workers and employers can submit a report through the support/report form and
track their own reports. A report can target a job, a user, or the platform in
general. Administrators can filter their queue to open versus closed cases,
resolve or dismiss with a reason, remove a reported listing, and optionally
suspend the listing's employer. A removal changes the job to `REMOVED`; its
owner cannot reopen or edit it. Each moderation decision records admin identity,
reason, and time.

## Admin verification review

An admin opens the role-filtered pending queue, reviews consent and evidence
metadata, and opens an evidence document only after entering a case reason. The
backend issues a two-minute, single-use private link and records issuance and
successful access. The admin approves or rejects the request with a reason;
the record stores reviewer ID and decision timestamp and is retained in
verification history. Profile owners cannot submit verification results through
ordinary profile APIs. Dashboard counts are aggregate and never include
verification document contents.

## Administrative dashboard and user management

The admin dashboard reads live counts for total workers, employers and jobs;
active unexpired open jobs; filled jobs; pending applications; separate worker
and employer verification queues; suspended accounts; unique reported jobs and
users; and open/in-review reports. Admins can search worker/employer names or
phone numbers (masked in results), inspect a safe account summary, review
authorized profile details, and read account status/admin-action history.
Suspension and reactivation require a reason and invalidate existing sessions.
The last active admin cannot be suspended, and an admin cannot suspend themself.

## Local Compose smoke verification

The full stack was exercised through the public Caddy origin at
`http://localhost:8081` because host port 8080 was already occupied. The
verified workflows used the local `dev` profile and MySQL volume:

- Registered worker and employer accounts using OTP challenge, verification,
  and role-specific registration; then signed in to each account.
- Saved both profile forms, including worker preferences and employer private
  profile details.
- Created an employer job draft, published it, and found it through worker
  city/locality/category search.
- Saved the listing, applied as a worker, confirmed it appeared in the worker
  application list, and shortlisted that application from the owning employer
  account.
- Loaded live admin dashboard statistics, submitted a job report, resolved the
  report with a reason, and recorded a keep-listing moderation decision.
- Confirmed same-origin `/api/v1/` requests and successful API responses for
  the tested workflows.

This is a local integration smoke test, not a production-readiness or external
SMS delivery test. The development OTP is exposed only by the local profile.
Test accounts and records remain in the named Compose volumes until those
local volumes are explicitly removed.

## Decisions needed to finalize workflows

- What can a worker do after an application is accepted?
- Does acceptance automatically close a job or reject other candidates?
- Can users reapply after a rejection or withdraw after shortlisting?
- Which jobs require pre-publication moderation?
- When may exact addresses be disclosed, and how is worker consent captured?
- What verification document types, appeal/retry steps, and retention rules
  apply?
