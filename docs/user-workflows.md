# User workflows

These workflows describe intended behavior. Rules explicitly marked as open
must be confirmed before implementation.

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
    I -- No --> K[Create SUBMITTED application]
    K --> L[Employer manages applicant]
    L --> M[Worker sees status in own application list]
```

Only the employer that owns the job can see its applicant list. A worker sees
their own application status, not other applicants.

## Application state

```mermaid
stateDiagram-v2
    [*] --> SUBMITTED
    SUBMITTED --> SHORTLISTED: employer shortlists
    SUBMITTED --> ACCEPTED: employer accepts
    SUBMITTED --> REJECTED: employer rejects
    SUBMITTED --> WITHDRAWN: worker withdraws if policy permits
    SHORTLISTED --> ACCEPTED: employer accepts
    SHORTLISTED --> REJECTED: employer rejects
    SHORTLISTED --> WITHDRAWN: worker withdraws if policy permits
    ACCEPTED --> [*]
    REJECTED --> [*]
    WITHDRAWN --> [*]
```

Whether acceptance closes the job or other applications is not yet decided.
The backend must reject invalid transitions rather than allowing a client to
set arbitrary states.

## Identity verification

1. Worker or employer reads the purpose and privacy notice.
2. The user explicitly consents and submits a verification request.
3. The user uploads only an approved document type through a protected upload
   process.
4. The file is stored in private object storage; MySQL records an opaque key
   and minimal metadata.
5. An authorized admin opens the case; document access is authorized and
   audited.
6. The admin approves or rejects with a reason/code; the user sees the status.
7. Retention and deletion follow a defined policy.

OTP completion never skips these steps and does not change the identity
verification decision.

## Reporting, moderation, and suspension

```mermaid
flowchart TD
    R[Worker or employer submits abuse report] --> V[Validate target and rate limit]
    V --> Q[Create private report case]
    Q --> A[Admin reviews case]
    A --> D{Outcome}
    D -- No violation --> C[Resolve or dismiss with reason]
    D -- Listing violation --> M[Moderate/remove job with audit event]
    D -- Account risk --> S[Suspend account with reason and audit event]
    M --> C
    S --> C
    C --> N[Notify affected party only under approved disclosure policy]
```

Suspension blocks protected actions but preserves case and audit information
according to the retention policy. The reported user must not automatically
receive the reporter's identity.

## Admin verification review

An admin opens the pending queue, reviews consent and the submitted evidence,
records a decision, and optionally requests resubmission if that state is
approved as a product rule. Each view of a private document and each decision
creates an audit event. Admin statistics should be aggregate and should not
expose verification documents.

## Decisions needed to finalize workflows

- What can a worker do after an application is accepted?
- Does acceptance automatically close a job or reject other candidates?
- Can users reapply after a rejection or withdraw after shortlisting?
- Which jobs require pre-publication moderation?
- When may exact addresses be disclosed, and how is worker consent captured?
- What verification document types, appeal/retry steps, and retention rules
  apply?
