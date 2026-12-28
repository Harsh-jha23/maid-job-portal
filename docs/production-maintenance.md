# Production maintenance

## Routine schedule

### Daily automated checks

- Verify `saathi-backup.timer` last/next execution and successful backup journal
  result.
- Verify `saathi-monitor.timer`, systemd failures, host threshold events, and
  deployed container health.
- Confirm backup artifacts were uploaded and read-back verification completed.

### Weekly

- Review backend authentication/OTP abuse and API server-error event counts,
  container restarts, disk/memory/CPU alerts, and free-space trend.
- Review OCI service health and confirm home-region, quota, and Always Free
  eligibility have not changed. Stop before any action that may create paid
  usage.
- Check pending OS security updates and the protected SSH allowlist.

### Monthly

- Apply Ubuntu security updates during a planned maintenance window; reboot if
  required, then verify Docker, UFW, SSH key-only access, the application, and
  timers.
- Review local/offsite backup retention and object storage consumption.
- Review OCI IAM groups, customer-secret keys, SSH authorized keys, GitHub
  production environment reviewers, and deployment logs. Remove access only
  after confirming another authorized administrator remains.
- Review Docker image release SHA and available rollback SHA.

### Quarterly

- Run `deploy/test-backup-restore.sh` and perform a production-backup restore
  into a separate isolated target as described in
  `docs/restore-procedure.md`.
- Verify recovery point, version match, encryption-key custody, elapsed restore
  time, and that disposable test resources were removed.
- Rotate/review operational webhook and OCI customer-secret credentials under
  the organization's credential policy; test alert delivery after rotation.

## Safe release and rollback

Deploy only a full commit SHA already built by passing CI. The manually
dispatched `production` workflow takes a backup before releases after the initial
deployment, deploys the SHA, and checks public HTTPS/API/CSRF behavior. Confirm
its run result and health before announcing a release. A failed server
deployment invokes the local operations notifier; GitHub records and reports
workflow failures according to configured notification preferences.

Rollback changes application images only; it does not reverse database schema
migrations or restore user data. Check migration compatibility and obtain an
incident-owner decision before rollback or database restoration.

## Host security and updates

- SSH permits public-key authentication only and is limited to the configured
  trusted source CIDR in both OCI network rules and UFW. Re-check the admin
  source IP before changing either rule. Keep at least one working key-based
  session until a new connection is verified.
- Ubuntu unattended security updates are enabled. Review update/reboot status
  and schedule disruptive changes.
- Keep production `.env.prod`, TLS/CA material, rclone credential config,
  notifier endpoint, age key, and SSH private keys out of Git and GitHub
  deployment secrets. Server environment and cloud credentials are restricted
  to authorized administrators.
- Application containers use non-root UIDs, health checks, bounded logs,
  restart policies, read-only backend root filesystem, dropped capabilities,
  and resource limits. MySQL and backend ports remain unpublished.
- Re-test firewall state, SSH, backups, service health, and public TLS after OS,
  Docker, Compose, network, or certificate changes.

## Storage, logs, and end of service

Review host disk space before upgrades or restore operations. Keep Docker logs
bounded and preserve only incident-approved records. Do not add request-body,
cookie, authorization-header, OTP, password, residential-address, or document
logging. Confirm local and remote encrypted backups remain within their
35-day policy and Always Free storage allowance; stop if the Console indicates
that a resource would be paid.

At service retirement, perform approved user-data retention/deletion, remove
OCI access keys and GitHub deployment keys, revoke DNS records, preserve any
legally required backups, and securely destroy the offline age identity only
after all retained encrypted backups are intentionally expired or rendered
unrecoverable.
