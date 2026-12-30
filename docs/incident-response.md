# Production incident response

## Roles and first actions

1. The responder records the UTC start time, reporter, public symptoms, and
   affected services in the restricted incident record. Do not paste credentials,
   OTPs, tokens, identity documents, or user profile data into chat or tickets.
2. Confirm severity and appoint an incident lead. For suspected privacy/security
   exposure, restrict access and follow applicable legal and organizational
   notification requirements.
3. Preserve relevant deployment SHA, systemd journal entries, container
   health/restart state, OCI status, and backup timestamps. Store evidence with
   restricted access and a defined retention period.
4. Do not run destructive migrations, database restores, firewall changes, or
   bulk data exports without approval and a recovery plan.

## Triage commands

Run on the production VM over trusted-key SSH:

```bash
sudo systemctl --failed
sudo systemctl status saathi-backup.timer saathi-monitor.timer
sudo journalctl -u saathi-backup.service --since today
sudo journalctl -u saathi-notify@backup.service --since today
sudo journalctl -t saathi-monitor --since today
cd /opt/saathi
set -a
. ./.current-release
set +a
docker compose --project-name saathi-prod \
  --env-file .env.prod -f docker-compose.prod.yml ps
docker logs --tail=100 saathi-prod-backend-1
```

Container names can differ if Compose project settings changed; use
`docker ps --filter label=com.docker.compose.project=saathi-prod` to identify
them. Logs are bounded and may not retain an old event.

## Common incidents

### Public site or API unavailable

- Check OCI instance state, NSG/security-list rules, UFW, DNS, Caddy health, and
  certificate state. Preserve SSH access; do not open SSH globally.
- Check backend health and private HeatWave reachability/TLS. Do not expose
  backend port 8080 or database port 3306 to the internet.
- If caused by a release, use `deploy/rollback.sh` to restore the previous
  approved image digest pair, then repeat the public HTTPS, API health, cookie,
  and CSRF smoke checks.
- Escalate unresolved Oracle service/capacity incidents to the account owner.

### Failed backup or restore alert

- Inspect the backup and notifier units. A failed upload/read-back retains the
  local encrypted copy; confirm disk capacity and remote credentials/permissions.
- Do not print `.env.prod`, `rclone.conf`, MySQL option files, webhook config, or
  the age private identity while diagnosing.
- Resolve the root cause, run one manual backup, verify all artifacts and remote
  read-back, then re-enable/confirm the daily timer.
- If recovery is required, use `docs/restore-procedure.md`. Restore to a new
  target first and obtain explicit approval before a cutover. Never test a
  restore against production.

### Suspected credential or personal-data exposure

- Contain access without destroying relevant evidence; restrict SSH or revoke
  the relevant server-side credential with the account owner.
- Rotate the affected DB, SMS, OCI customer-secret, webhook, and/or SSH
  credentials through their authorized control planes. Update server-only
  configuration and validate service recovery.
- If the age private identity may be compromised, generate a new identity,
  rotate the public recipient, make a fresh backup, and preserve old-key custody
  decisions for backups still under retention.
- Review sanitized authentication/OTP/API events and admin audit events.
  Logs do not contain raw phone/IP values or tokens, so use authorized database
  review only when justified.
- Follow the organization's privacy and regulatory notification process.

## Recovery and closure

Keep production DB and SMS credentials on the server. GitHub Actions receives
only the deployment SSH key/known-host pin. After recovery, verify health,
database TLS, backups and timers, monitoring alerts, public TLS, and the
appropriate user workflows. Document timeline, impact, decisions, recovery
point, validation, follow-up actions, and any required notifications without
recording sensitive user data.
