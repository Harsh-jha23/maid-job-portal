# Database design

## Design principles

- Target MySQL 8. Use InnoDB, foreign keys, explicit indexes, and Flyway
  migrations.
- Use normalized tables for accounts, profiles, categories, schedules,
  applications, verification, and moderation.
- Keep public/searchable location separate from exact residential address.
- Keep verification files in private object storage. MySQL stores opaque
  storage keys and review metadata, not public file URLs.
- Store times in UTC and convert for display. Store currency explicitly.
- Use soft/state-based account and job lifecycle handling where audit or
  application history must remain available.
- Treat the following as a logical design, not an already-created schema.
  Exact SQL types, naming, retention, and migration ordering are implementation
  work.

## Entity relationship diagram

```mermaid
erDiagram
    USERS ||--o{ USER_ROLES : has
    ROLES ||--o{ USER_ROLES : assigned
    USERS ||--o| WORKER_PROFILES : owns
    USERS ||--o| EMPLOYER_PROFILES : owns
    USERS o|--o{ OTP_VERIFICATIONS : challenges
    USERS ||--o{ VERIFICATION_REQUESTS : submits
    USERS ||--o{ JOBS : posts
    USERS ||--o{ JOB_APPLICATIONS : applies
    USERS ||--o{ SAVED_JOBS : saves
    USERS ||--o{ REPORTS : reports
    USERS ||--o{ ADMIN_AUDIT_LOGS : performs
    WORKER_PROFILES ||--o{ WORKER_EXPERIENCES : has
    WORKER_PROFILES ||--o{ WORKER_CATEGORIES : selects
    WORK_CATEGORIES ||--o{ WORKER_CATEGORIES : classifies
    WORKER_PROFILES ||--o{ WORKER_PREFERRED_LOCATIONS : prefers
    WORKER_PROFILES ||--o{ WORKER_AVAILABILITY : defines
    EMPLOYER_PROFILES ||--o| EMPLOYER_PRIVATE_ADDRESSES : has
    JOBS ||--o{ JOB_CATEGORIES : tagged
    WORK_CATEGORIES ||--o{ JOB_CATEGORIES : classifies
    JOBS ||--o{ JOB_WORKING_DAYS : schedules
    JOBS ||--o| JOB_PRIVATE_LOCATIONS : locates
    JOBS ||--o{ JOB_APPLICATIONS : receives
    JOBS ||--o{ SAVED_JOBS : saved
    VERIFICATION_REQUESTS ||--o{ VERIFICATION_DOCUMENTS : includes
    USERS o|--o{ VERIFICATION_REQUESTS : reviews
    USERS o|--o{ REPORTS : target_user
    JOBS o|--o{ REPORTS : target_job
```

The reviewer and report-target relationships above are optional roles of the
`users` and `jobs` relationships. `REPORTS` must target exactly one of a user
or a job. A verification request may have no reviewer until it is decided.

## Tables

All primary keys below are generated surrogate IDs unless stated otherwise.
Use UTC `created_at`/`updated_at` timestamps where lifecycle tracking is useful.

### Identity and roles

| Table | Important columns and constraints |
|---|---|
| `users` | `id` PK; `phone_e164` UNIQUE NOT NULL; `password_hash` NOT NULL; `account_status` (`PENDING`, `ACTIVE`, `SUSPENDED`, `CLOSED`); `phone_verified_at` nullable; `created_at`, `updated_at`, `suspended_at` nullable. Do not store plaintext password or OTP. |
| `roles` | `id` PK; `code` UNIQUE NOT NULL (`WORKER`, `EMPLOYER`, `ADMIN`); `name`. Seed role rows via migration. |
| `user_roles` | `user_id` FK; `role_id` FK; composite PK (`user_id`, `role_id`). Service rules enforce allowed profile/role combinations and restrict admin grants. |
| `otp_verifications` | `id` PK; nullable `user_id` FK for pre-registration challenge; `phone_e164`; `purpose`; keyed `code_verifier`; `expires_at`; `attempt_count`; `send_count`; `consumed_at`; optional keyed `grant_verifier`, `grant_expires_at`, and `grant_consumed_at`; `created_at`. Never store the delivered code or raw verification grant. Expired challenges/grants are removed or expired by a defined retention process. |

Phone uniqueness must use a normalized E.164 representation. Account closure
and phone-number reuse policy need a product decision; do not silently make an
old audit trail appear to belong to a new person.

### Worker data

| Table | Important columns and constraints |
|---|---|
| `worker_profiles` | `user_id` PK and FK to `users`; `full_name`; `date_of_birth` NOT NULL; optional profile summary; preferred salary minimum/maximum and `currency_code`; `created_at`, `updated_at`. Backend checks age >= 18 at registration and uses a defined date/time zone rule. Check min salary <= max salary when both exist. |
| `worker_experiences` | `id` PK; `worker_user_id` FK; role/description; optional start/end dates; optional employer name only if needed; created timestamp. Check end date is not before start date. |
| `work_categories` | `id` PK; unique stable `code`; display `name`; `active` flag. Seed categories including cleaning, cooking, childcare, elderly care, and other. |
| `worker_categories` | FKs `worker_user_id`, `category_id`; composite PK. Supports many categories per worker. |
| `worker_preferred_locations` | `id` PK; `worker_user_id` FK; `city`, optional `locality`, `postal_code`, `region_code`, `country_code`; optional priority. Index by worker and by location lookup fields. This is private profile data. |
| `worker_availability` | `id` PK; `worker_user_id` FK; `day_of_week`; optional preferred start/end times; optional maximum hours/day. Check one row per worker/day (UNIQUE) and valid time ordering when both times exist. |

Do not add sensitive demographic fields without a specific product requirement.
The date of birth is collected only to enforce the adult-worker rule and should
not be shown publicly.

### Employer and job data

| Table | Important columns and constraints |
|---|---|
| `employer_profiles` | `user_id` PK/FK; display/contact name; optional household description; timestamps. Avoid making a private phone number public through this row. |
| `employer_private_addresses` | `employer_user_id` PK/FK; address lines, city/locality, postal code, region/country, timestamps. Restrict reads to explicit authorized use; do not include address lines in public DTOs. |
| `jobs` | `id` PK; `employer_user_id` FK; title; duties/expectations; status (`DRAFT`, `PUBLISHED`, `PAUSED`, `EXPIRED`, `CLOSED`, `REMOVED`); salary min/max; currency; payment frequency; hours/day or equivalent agreed schedule fields; food/accommodation flags; coarse city/locality/postal code; published/expiry timestamps; created/updated. Check valid salary range and expiry after publish time. |
| `job_private_locations` | `job_id` PK/FK; exact address and optional directions; created/updated. Separate from fields used for search. Access is explicitly governed and is not public by default. |
| `job_categories` | FKs `job_id`, `category_id`; composite PK. A job may request multiple categories. |
| `job_working_days` | FKs `job_id`, `day_of_week`; composite PK. Use a check/enum domain for valid day values. |

The employer owns each job through `jobs.employer_user_id`. Authorization must
check that ownership in the service for every read or mutation of a private job
or its applicants.

### Applications and saved jobs

| Table | Important columns and constraints |
|---|---|
| `job_applications` | `id` PK; `job_id` FK; `worker_user_id` FK; status (`SUBMITTED`, `SHORTLISTED`, `ACCEPTED`, `REJECTED`, `WITHDRAWN`); applied/updated timestamps; optional decision timestamp. UNIQUE (`job_id`, `worker_user_id`) prevents duplicate applications. |
| `saved_jobs` | FKs `worker_user_id`, `job_id`; composite PK. `created_at`. A worker can save a job once. |

Enforce allowed application state transitions in the service, not just by
accepting arbitrary status values. Preserve history either in an application
status history table or in audit events if the product needs a full timeline;
confirm the desired history/retention before implementation.

### Verification and trust

| Table | Important columns and constraints |
|---|---|
| `verification_requests` | `id` PK; `subject_user_id` FK; `request_type`; status (`SUBMITTED`, `IN_REVIEW`, `APPROVED`, `REJECTED`, `CANCELLED`); `consented_at`; submitted/decided timestamps; nullable `reviewer_user_id` FK to `users`; decision reason/code; timestamps. |
| `verification_documents` | `id` PK; `verification_request_id` FK; opaque `storage_key` UNIQUE; document type; upload time; optional checksum/content type/size; scan status; deletion timestamp. Never store a public URL or document content in this table. |
| `reports` | `id` PK; `reporter_user_id` FK; nullable `target_user_id` FK; nullable `target_job_id` FK; category; description; status (`OPEN`, `UNDER_REVIEW`, `RESOLVED`, `DISMISSED`); assigned admin FK; outcome; timestamps. CHECK exactly one target is set. |
| `admin_audit_logs` | `id` PK; `admin_user_id` FK; action; target type and ID; timestamp; request/correlation ID; minimal structured metadata. Append-only in application behavior; never put OTPs, passwords, document contents, or unnecessary PII in metadata. |

Verification documents require a separate storage lifecycle and access-control
policy. A document reference in MySQL is not sufficient authorization to
download the object.

## Relationships and cardinality

- A `users` row has one or more role assignments, but the normal product
  invariant is one primary worker or employer role per account. Admin may be
  an additional restricted grant.
- A worker account has one worker profile, many experience records, preferred
  locations, availability rows, and category links.
- An employer account has one employer profile and optional private address;
  it can own many jobs.
- A job has one employer, many category and working-day links, many
  applications, and optional private location details.
- A worker may apply to many jobs and each job may receive many applications;
  the unique pair prevents duplicate applications.
- A worker may save many jobs; the unique pair prevents duplicate saved rows.
- A user may submit multiple verification requests over time. Each request can
  have multiple private document references and at most one final reviewer.
- A report has one reporter and exactly one target: either a user or a job.
- Admin audit events reference the acting admin and identify the target without
  copying its full sensitive record.

## Indexes

Create indexes for foreign keys and common query paths. Proposed indexes:

| Table | Index |
|---|---|
| `users` | UNIQUE (`phone_e164`); (`account_status`, `created_at`) for admin account queues. |
| `user_roles` | PK (`user_id`, `role_id`); index (`role_id`, `user_id`) for role-scoped queries. |
| `otp_verifications` | (`phone_e164`, `purpose`, `created_at`); (`expires_at`, `consumed_at`); `user_id` where populated. |
| `worker_experiences` | (`worker_user_id`, `start_date`). |
| `worker_categories` | PK (`worker_user_id`, `category_id`); reverse index (`category_id`, `worker_user_id`). |
| `worker_preferred_locations` | (`city`, `locality`, `postal_code`); (`worker_user_id`). |
| `jobs` | (`status`, `city`, `locality`, `postal_code`); (`employer_user_id`, `status`, `created_at`); (`status`, `expires_at`); salary range columns as query plans justify. |
| `job_categories` | PK (`job_id`, `category_id`); reverse index (`category_id`, `job_id`). |
| `job_applications` | UNIQUE (`job_id`, `worker_user_id`); (`worker_user_id`, `status`, `applied_at`); (`job_id`, `status`, `applied_at`). |
| `saved_jobs` | PK (`worker_user_id`, `job_id`); (`worker_user_id`, `created_at`). |
| `verification_requests` | (`status`, `submitted_at`); (`subject_user_id`, `submitted_at`); (`reviewer_user_id`, `decided_at`). |
| `reports` | (`status`, `created_at`); (`assigned_admin_user_id`, `status`); (`target_user_id`); (`target_job_id`). |
| `admin_audit_logs` | (`admin_user_id`, `created_at`); (`target_type`, `target_id`, `created_at`); (`created_at`). |

Location and salary search can require query-plan tuning as data grows. Avoid
adding redundant indexes without measuring; each index costs storage and slows
writes. If text search later requires a dedicated search engine, that is a
separate architecture decision.

Salary filters should have a documented range-overlap meaning: a job matches
when its offered range overlaps the worker's requested range. Confirm how a
missing minimum or maximum is interpreted before implementation.

## Constraints and integrity rules

- Every profile, application, saved job, report, and verification reference
  uses a foreign key with deliberate delete behavior. Prefer restrictive deletes
  where records are needed for audit/history.
- UNIQUE `users.phone_e164`; unique (`job_id`, `worker_user_id`) applications;
  unique (`worker_user_id`, `job_id`) saved jobs.
- Check salary minimum is nonnegative and does not exceed maximum when both
  are supplied.
- Enforce role/profile compatibility and allowed state transitions in the
  service layer; a simple FK cannot express every cross-table business rule.
- Enforce worker age at registration in backend logic. A stored date-of-birth
  check alone is not enough because age changes over time.
- Enforce one report target with a database CHECK constraint where supported
  by the deployed MySQL 8 version, and repeat validation in the service.
- Use non-null constraints for mandatory fields, bounded string lengths, valid
  category references, and a defined currency/payment-frequency domain.
- Prevent public access to exact address and verification-document fields by
  using separate queries/DTOs and authorization checks, not only UI hiding.

## Deletion, retention, and migrations

Define retention rules before production for OTP challenges, closed accounts,
reports, admin audit logs, and identity documents. Deleting a user must not
accidentally erase required legal/audit evidence or orphan private objects.
Apply schema changes only through Flyway migrations. Test migration upgrades
and constraints against MySQL-compatible Testcontainers infrastructure.

## Decisions still needed

- How long are verification documents retained after rejection, approval, or
  account closure?
- Can users close accounts, and how are phone numbers and audit history handled?
- Which exact currency and payment-frequency values are valid?
- Is full application status history required as a dedicated table?
- Which address-sharing event authorizes a worker to see an exact employer
  address?
