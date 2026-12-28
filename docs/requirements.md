# Product requirements

## Purpose and scope

The portal connects domestic workers looking for work with households looking
for workers. It supports three roles: `WORKER`, `EMPLOYER`, and `ADMIN`.
Workers search and apply for jobs; employers publish jobs and manage applicants;
admins operate the platform and review trust-and-safety cases.

This document records the supplied business requirements and clarifies the
minimum behavior needed to design the system. Where a policy was not supplied,
the recommendation is marked as an **open decision**, not treated as an
approved business rule.

## Roles and account rules

| Role | Main capabilities |
|---|---|
| Worker | Maintain a worker profile, search and save jobs, apply, track applications, and request identity verification. |
| Employer | Maintain an employer profile, request verification, publish multiple jobs, and manage applicants for their own jobs. |
| Admin | Manage accounts, review verification and abuse reports, moderate listings, and view platform statistics. |

- A person must be at least 18 years old to register as a worker. The backend
  must enforce this rule; browser validation is only a usability aid.
- Phone OTP proves control of a phone number. It is not identity verification
  and must not approve a verification request.
- Account registration, phone verification, identity verification, and
  account suspension are separate states.
- **Recommendation:** one user account has one primary portal role. Admin
  access is granted separately and only by an authorized administrator.
- A suspended account cannot sign in or perform protected actions. Its records
  remain available for authorized review and audit rather than being silently
  deleted.

## Worker requirements

### Registration and profile

- Provide a worker-specific registration and login experience.
- Collect a phone number and verify its control using OTP.
- Collect date of birth and reject registration if the person is under 18.
- Allow workers to edit personal details, preferred work locations, skills,
  work experience, and work preferences.
- Represent categories such as cleaning, cooking, childcare, elderly care, and
  other domestic work as selectable categories; allow multiple categories.
- Record preferred salary and currency, preferred hours/days, and relevant
  availability.
- Show phone-verification and identity-verification status separately.
- Let a worker submit an identity-verification request only after giving
  informed consent.

### Job discovery and applications

- Search published jobs by city, locality, and PIN/postal code.
- Filter results by salary, category, working hours, and whether accommodation
  is available.
- Show job duties and expectations, salary and payment frequency, schedule,
  food/accommodation availability, and a coarse location.
- Do not show a complete residential address in public job search or job details.
- Allow a worker to apply once to a job, save/unsave jobs, and see their own
  application status.
- **Recommendation:** a worker may withdraw an application until it is accepted
  or otherwise closed; confirm the exact rule before implementation.

## Employer requirements

### Registration and profile

- Provide an employer-specific registration and login experience.
- Verify phone-number control by OTP, separately from identity verification.
- Allow an employer to maintain a profile and submit an identity-verification
  request with consent.
- Store private residential address details separately from public location
  fields. Public views expose only the approved coarse location.

### Job publishing and applicant management

- An employer can create and manage multiple job postings.
- A job includes a title, complete duties and expectations, categories,
  salary/range and payment frequency, working hours/days, food and accommodation
  availability, and city/locality/PIN code.
- Employers can manage active and expired jobs. Expired jobs must not accept
  new applications.
- An employer can view applicants only for that employer's own jobs, then
  shortlist, accept, or reject them.
- **Open decision:** whether accepting an applicant automatically rejects or
  closes other applications for the same job.
- **Open decision:** whether job edits that materially change duties or pay
  require re-moderation or notify existing applicants.

## Admin requirements

- Search and manage worker and employer accounts.
- Review consent-based identity-verification requests and approve or reject
  them with a recorded decision.
- Suspend suspicious accounts and record a reason.
- Review and moderate job listings.
- Review fraud and abuse reports and record their outcomes.
- View platform statistics without exposing unnecessary personal or document
  data.
- Record security- and moderation-relevant actions in administrative audit
  logs. Audit records must not be editable through normal admin workflows.

## Privacy and safety requirements

- Never treat phone OTP as proof of a person's legal identity.
- Collect only the identity information needed for a defined verification
  purpose. Do not collect Aadhaar numbers or equivalent sensitive identifiers
  by default.
- Obtain clear, purpose-specific consent before collecting verification
  documents.
- Keep document objects private; authorize every view/download and avoid
  permanent public links.
- Do not expose full home addresses publicly. Restrict exact addresses and
  other private information to users with an explicit business need.
- Provide a reporting mechanism for fraud and abuse and an administrative
  suspension/moderation path.
- Define retention and deletion rules for verification documents, OTP
  challenges, reports, and account data before production launch.

## Quality and operational requirements

- Use the fixed stack in the repository README: static HTML/CSS/vanilla
  JavaScript, Java 21/Spring Boot/Spring Security, REST, MySQL 8, Spring Data
  JPA/Hibernate, Flyway, Maven, JUnit 5/Mockito/Testcontainers, Docker/Compose,
  Caddy, Oracle Cloud, and GitHub Actions.
- Keep a modular monolith with the frontend in a separate directory.
- Use one public production origin: Caddy serves frontend assets and proxies
  `/api/*`; browser code uses relative URLs such as `/api/v1/jobs`.
- Use server-side sessions, BCrypt, CSRF protection, backend validation, and
  role- and ownership-based authorization.
- Keep development, test, and production configuration separate. Never commit
  secrets or `.env` files.
- Important business and security rules require automated tests. No feature is
  considered verified merely because its UI is present.

## Acceptance themes

The product is acceptable only when:

1. A worker under 18 is rejected by backend registration validation.
2. Phone verification and identity verification have distinct workflows and
   status.
3. Workers can discover jobs with the required location and preference filters,
   while private addresses remain hidden.
4. Employers can manage only their own listings and applicants.
5. Admin actions are role-protected, auditable, and do not expose documents to
   unauthorized users.
6. Abuse reporting, suspension, job moderation, and verification decisions
   have traceable outcomes.
7. The public browser uses the same-origin API architecture described in the
   system architecture.
