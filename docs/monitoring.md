# Production monitoring and logging

## Health and database connectivity

- Spring Boot Actuator exposes only `/actuator/health`. Component details are
  disabled. The endpoint is not published to a host port and is reachable only
  on the private Docker application network.
- The readiness health group includes Spring readiness state and the database
  health indicator. Docker health-checks the readiness endpoint; database
  connection or startup failures keep the backend unhealthy. Caddy has its own
  internal health endpoint and container health check.
- Both containers use `restart: unless-stopped`; backend and Caddy use health
  checks, resource limits, bounded container logs, and no-new-privileges.
- The backend runs as UID/GID 10001. Caddy runs as UID/GID 10001 with only
  `NET_BIND_SERVICE` added for ports 80/443. The backend and DB have no published
  ports.

## Structured logs and privacy

Spring Boot writes ECS JSON to stdout. Request IDs are added to MDC and returned
as `X-Request-Id`. Security events include categorical events for failed
password login, rejected OTP verification, rate-limited login/OTP activity,
and server/API errors. They deliberately omit phone numbers, IP addresses,
challenge IDs, passwords, OTPs, cookies, session/access tokens, request bodies,
full URLs, residential addresses, identity documents, and other profile data.
Unexpected API failures are logged without exception messages/stack traces to
avoid leaking SQL or user data.

Docker's `local` log driver retains at most five 10 MiB files per container.
Host systemd journal retention is configured for 14 days. Access to Docker,
the journal, backup files, and OCI object credentials is restricted to the
server's authorized administrator/root accounts. Do not turn on request-body or
header logging in Caddy, Spring, a proxy, or an external APM agent.

## Host and application signal collection

`saathi-monitor.timer` samples the root filesystem, available memory, one-minute
CPU load, and deployed container state every five minutes. It records
sanitized key/value events in the systemd journal, and sends a webhook alert
when a new incident state crosses the thresholds:

- disk use at or above 85%;
- memory use at or above 90%;
- one-minute load average above 1.5 times the allocated CPU count;
- backend/Caddy absent, stopped, or unhealthy after the first successful
  release;
- at least 10 failed logins, 20 rejected OTP verifications, 5 OTP rate limits,
  or 10 API 5xx responses in the preceding five minutes.

It avoids repeated notifications for an unchanged incident and records recovery
in the journal. Docker health checks also provide fast local detection.

Configure an HTTPS webhook in `/etc/saathi/operations-alert.curl` as described
in `docs/backup-policy.md`. Keep the endpoint secret and restricted to
`root:saathi-deploy` mode 0640. Without
this manual configuration, alerts are visible only in the local journal. The
notifier sends a Slack-compatible `{"text":"..."}` JSON POST; adapt and review
`deploy/notify-ops.sh` for another provider's payload contract.

Security-event and API-error JSON events can be queried with:

```bash
docker compose --project-name saathi-prod --env-file /opt/saathi/.env.prod \
  -f /opt/saathi/docker-compose.prod.yml logs --since 1h backend
sudo journalctl -t saathi-monitor --since today
sudo systemctl --failed
```

Use authorized operators to review event counts and correlate by request ID;
do not export raw records to a third-party service until its privacy, access,
retention, and residency controls have been approved.

## Deployment and offsite alerting

A failed server-side deployment calls the notifier helper; a failed scheduled
backup triggers its systemd `OnFailure` notifier. GitHub Actions also retains
the manual deployment run and its status. Repository administrators should
configure their GitHub notification preferences for production workflow
failures. An OCI Monitoring/Logging agent, external metrics collector, SMS
escalation, and public synthetic checks are not installed or configured by this
repository and require a separate reviewed cloud setup.
