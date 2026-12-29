# OCI Always Free production deployment

This is a manual infrastructure runbook plus an explicitly dispatched application
deployment. **It does not create, upgrade, or modify OCI resources.** Do not select
or create anything unless the OCI Console labels it **Always Free**. If an
Always-Free choice is unavailable, stop; do not select a paid shape or upgrade
the tenancy.

## 1. Check account eligibility and current free limits first

Checked against Oracle's published documentation on **2026-12-29**:

- In the Commercial realm, one MySQL HeatWave Always Free DB system is available
  per tenancy, in the tenancy's **home region**. It uses `MySQL.Free`, has a fixed
  **50 GiB** storage allocation, and can include one `HeatWave.Free` node. It is
  standalone, has automatic backups with one-day retention, no point-in-time
  recovery, no SLA, and no Oracle Support eligibility.
- Always Free resources are not available in OCI Government Cloud regions.
- Always Free Ampere A1 is **1,500 OCPU-hours and 9,000 GB-hours per month**,
  equivalent to **2 OCPUs and 12 GB RAM total** across the tenancy. A single
  `VM.Standard.A1.Flex` VM at 2 OCPUs / 12 GB fits exactly if no other A1
  instances consume the quota. The requested Ubuntu image and shape must show
  Always Free eligibility in the Console.
- The Always Free block-volume allowance is shared across boot and block
  volumes. Use the VM's default 50 GB boot volume; do not add an unverified
  volume or paid storage.
- OCI's published A1 terms warn that idle Always Free instances can be reclaimed
  when CPU, network, and (for A1) memory utilization stay below their stated
  thresholds for seven days. The free MySQL service has no SLA.

Oracle requires accurate account and billing/contact details for verification.
Sign-up may request a supported credit/debit card for identity checks and can
place a temporary authorization hold; Oracle says these are normally removed by
the bank in several days and are not an actual charge. Only one Free Tier account
per person is permitted. Regional/service availability and account verification
can delay access.

**Capacity stop condition:** if A1 reports out of host capacity, or MySQL.Free /
the Always Free template is absent, do not switch regions, choose another paid
shape, or upgrade. Stop provisioning. Alternatives are to wait and retry later
within the home region, or separately evaluate another architecture. A paid
upgrade or paid alternative requires your explicit cost review and approval.

References:

- [OCI Always Free resources and limits](https://docs.oracle.com/en-us/iaas/Content/FreeTier/freetier_topic-Always_Free_Resources.htm)
- [MySQL HeatWave Always Free features](https://docs.oracle.com/en-us/iaas/mysql-database/doc/features-mysql-heatwave-service.html)
- [Create an Always Free DB system](https://docs.oracle.com/en-us/iaas/mysql-database/doc/creating-always-free-db-system.html)
- [Oracle Free Tier account FAQ](https://www.oracle.com/cloud/free/faq/)

## 2. Create the OCI network manually

Use the tenancy's **home region** throughout. In the Console, open **Networking
→ Virtual Cloud Networks** and create/select a VCN with:

1. A public subnet for the single Ubuntu VM, with an Internet Gateway and a
   default route to that gateway. The VM needs outbound HTTPS for package/image
   downloads and inbound HTTP/HTTPS for Caddy/ACME.
2. A private subnet for MySQL HeatWave, with no public IP route or Internet
   Gateway route. Keep the DB endpoint private.
3. VCN DNS resolution/hostnames enabled so the private MySQL endpoint FQDN can
   resolve from the VM.

Create two NSGs in the VCN before attaching resources:

**`SaathiAppNSG` on the VM VNIC**

- Ingress TCP 22 only from your current trusted public IPv4 `/32` (or a narrow
  trusted IPv6 CIDR if you administer over IPv6).
- Ingress TCP 80 and 443 from the public Internet. Do not add 8080, 3306, or
  33060 ingress rules.
- Egress TCP 3306 with destination type **Network Security Group** and target
  `SaathiMySQLNSG`.
- Permit outbound DNS and HTTPS needed for DNS, updates, GHCR, and certificate
  renewal. Do not expose SSH to `0.0.0.0/0` or `::/0`.

**`SaathiMySQLNSG` on the DB system**

- Ingress TCP 3306 with source type **Network Security Group** and source
  `SaathiAppNSG`.
- Do not add public CIDR ingress, a public MySQL endpoint, or TCP 33060 unless
  you have a separately approved administrative need.
- Keep stateful rules enabled.

OCI NSG and subnet security-list rules are additive. Review the VCN's default
security lists and remove any broad VCN-wide/all-protocol rule that would also
permit database traffic. A restrictive NSG does not cancel a permissive
security-list rule.

## 3. Create MySQL HeatWave Always Free

In the Console, open **Databases → MySQL HeatWave → DB Systems → Create DB
System**:

1. Select the **Always Free** template and verify `MySQL.Free` (and, if wanted,
   one `HeatWave.Free` node) and fixed 50 GiB storage are displayed.
2. Select the home region, intended compartment, and private subnet from the VCN
   above. Attach `SaathiMySQLNSG`.
3. Create a strong DB administrator password and store it in your password
   manager. This administrator is for initial database/user setup only; it is
   **not** the application's DB account.
4. Do not enable a public endpoint, a public load balancer, high availability,
   extra storage, or any option that is not marked Always Free.
5. If the Always Free template/label is missing or the Console warns of a
   charge, cancel and stop. Wait/retry or ask before considering paid options.

Wait until the DB system and its primary endpoint report `ACTIVE`. From its
**Connections** details record the private endpoint's **internal FQDN** and
port 3306. Use that FQDN (not an IP address) for `DB_HOST`; hostname verification
requires the name to match the server certificate.

Using an approved MySQL client from the VM or another authorized private-network
host, connect with the administrator account and create the application schema
and scoped accounts. Replace the schema and generated passwords as appropriate:

```sql
CREATE DATABASE saathi CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE USER 'saathi_app'@'%' IDENTIFIED BY '<generated-app-password>' REQUIRE SSL;
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES
  ON saathi.* TO 'saathi_app'@'%';

CREATE USER 'saathi_backup'@'%' IDENTIFIED BY '<generated-backup-password>' REQUIRE SSL;
GRANT SELECT, SHOW VIEW, TRIGGER
  ON saathi.* TO 'saathi_backup'@'%';
```

The app grant is schema-scoped and supports current Flyway migrations plus
application DML; it is not a global administrator grant. The separate backup
account is read-only. Network access is further limited to the VM's NSG. Do not
grant either account global privileges.

Download the MySQL HeatWave CA certificate using the OCI-supported Console
workflow. Keep the original PEM certificate for the encrypted dump tool. Create
a PKCS12 truststore containing the CA for Connector/J:

```bash
sudo install -d -o root -g saathi-deploy -m 0750 /opt/saathi/secrets
sudo install -o root -g saathi-deploy -m 0644 mysql-ca.pem \
  /opt/saathi/secrets/mysql-ca.pem
sudo keytool -importcert -trustcacerts -alias oci-mysql-ca \
  -file /opt/saathi/secrets/mysql-ca.pem \
  -keystore /opt/saathi/secrets/mysql-ca-truststore.p12 \
  -storetype PKCS12
sudo chown root:saathi-deploy /opt/saathi/secrets/mysql-ca-truststore.p12
sudo chmod 0644 /opt/saathi/secrets/mysql-ca-truststore.p12
```

`keytool` prompts for a truststore password and certificate confirmation. Use a
new random alphanumeric password and put it only in the restricted server
environment file. Compare the downloaded CA fingerprint with the fingerprint
shown in the authenticated OCI source before accepting it. The CA and truststore
contain public trust material, not private keys; they must be readable by the
non-root backend UID. Never put the truststore password or DB passwords in GitHub.

## 4. Create the Ubuntu ARM VM

In **Compute → Instances → Create instance**:

1. Select the home region and the Always-Free-eligible Ubuntu 24.04 LTS ARM64
   image. Confirm the Console shows an ARM image.
2. Select shape `VM.Standard.A1.Flex`, set **2 OCPUs and 12 GB memory**, and
   confirm this remains within the tenancy's displayed Always Free quota. If
   the quota is already partly used, lower the allocation or stop; do not exceed
   the free total.
3. Use a 50 GB boot volume; do not add unverified storage.
4. Put the VM in the public subnet and attach `SaathiAppNSG`. Assign an
   ephemeral public IPv4 address. Do not create a paid load balancer or NAT
   Gateway.
5. Add your locally generated SSH **public** key. Keep the private key only on
   your workstation. Confirm port 22 is restricted to your trusted IP in both
   the NSG and subnet security list.

If `VM.Standard.A1.Flex` reports out of capacity or does not show as Always Free,
stop. Do not click an upgrade or select a paid shape.

Connect using the Ubuntu image's documented default account, then update the OS
and verify it reports Ubuntu 24.04 and `aarch64`/`arm64`. Install no application
credentials yet.

## 5. Restrict the host firewall and install Docker

From the repository on the VM, run setup over the SSH session. Set the trusted
CIDR to the same current public IP `/32` permitted in OCI:

```bash
TRUSTED_SSH_CIDR=203.0.113.10/32
sudo env SSH_CONNECTION="$SSH_CONNECTION" \
  bash ./deploy/setup-server.sh "$TRUSTED_SSH_CIDR"
```

If the repository is public, a temporary checkout is sufficient. For a private
repository, transfer a checkout from your workstation or use a short-lived,
read-only repository credential for this initial manual step, then remove that
credential. The production GitHub workflow later copies only the deployment
configuration over the SSH connection; it does not need a GitHub token on the VM.

The script refuses to run unless this is Ubuntu 24.04 ARM64, verifies that the
current SSH peer is inside the supplied narrow CIDR, and refuses an already
active UFW firewall. It installs Docker Engine/Compose/Buildx, age, rclone,
unattended security updates, and UFW; configures bounded Docker/journal logs;
adds the login user to the Docker/deployment groups; opens only SSH from the
trusted CIDR plus TCP 80/443; and copies deployment/monitoring units to
`/opt/saathi`. It disables SSH password/root login only after checking the
login user's authorized key and effective `sshd` configuration. Verify a new
key-based SSH connection before closing the current session. Log out and back
in after the setup finishes.

OCI NSGs remain the outer firewall. Docker-published ports can bypass some UFW
filtering paths, so the Compose file publishes only 80 and 443; the backend has
no published host port and MySQL is not a container. Do not add other published
ports.

## 6. Configure DNS, production secrets, and encrypted backups

### DNS

For DuckDNS, create a domain at [duckdns.org](https://www.duckdns.org/) and
record the label and token in your password manager. The site domain will be
`<label>.duckdns.org`. Create the token file directly on the VM (do not pass the
token in a command-line argument):

```bash
sudo install -o root -g root -m 0600 /dev/null /etc/saathi/duckdns.env
sudoedit /etc/saathi/duckdns.env
```

Put only these values in that file, without quotes or spaces:

```ini
DUCKDNS_DOMAIN=your-label
DUCKDNS_TOKEN=your-secret-token
```

Then run and enable the installed updater:

```bash
sudo systemctl start duckdns-update.service
sudo systemctl enable --now duckdns-update.timer
sudo systemctl status duckdns-update.timer
sudo journalctl -u duckdns-update.service --since today
```

The updater sends the token over HTTPS every five minutes and does not print it
to logs. For your own domain, set its A record to the VM's public IP instead.
Do not publish an AAAA record unless IPv6 routing and firewall access are
configured and tested; a stale AAAA record can break ACME validation.
Before starting Caddy, confirm the public DNS answer matches the VM's public IP
from an external resolver and allow for DNS propagation.

### App and DB credentials

Create the production file from the secret-free template. Keep it on the VM,
never in the repository or GitHub Actions:

```bash
cd /opt/saathi
sudo cp .env.prod.example .env.prod
sudo chown root:saathi-deploy .env.prod
sudo chmod 0640 .env.prod
sudoedit .env.prod
```

Set `DOMAIN`, lowercase `GHCR_IMAGE_NAMESPACE=ghcr.io/<owner>/<repo>`, the
private `DB_HOST`, schema/user/password, truststore password and paths, OTP
pepper, HTTPS SMS endpoint/key/sender, and backup values. Use fresh random
secrets (`openssl rand -hex 32` is suitable for hex-valued secrets). The DB
username/password must match `saathi_app`; backup username/password must match
the separate read-only account. `MYSQL_CLIENT_IMAGE` must use the same MySQL
major.minor version as the HeatWave deployment (for example `mysql:8.4` only
when the Console reports 8.4); each backup checks the live server version and
stops on mismatch. Keep generated passwords hexadecimal so the backup's MySQL
option-file parser handles them safely. Keep
`ADMIN_BOOTSTRAP_ENABLED=false` initially.

For the first administrator only, set `ADMIN_BOOTSTRAP_ENABLED=true` and set
`ADMIN_BOOTSTRAP_PHONE` plus a unique strong `ADMIN_BOOTSTRAP_PASSWORD` in the
server file before the first deployment. After the first successful admin sign
in, immediately change the flag to `false`, remove both bootstrap values, and
recreate only the backend with the same image:

```bash
cd /opt/saathi
set -a
. ./.current-release
set +a
docker compose --project-name saathi-prod \
  --env-file .env.prod -f docker-compose.prod.yml up -d --no-build --force-recreate backend
```

The production bootstrap deliberately fails startup if an administrator already
exists while the flag remains enabled. Never leave bootstrap credentials enabled
for subsequent deployments.

Create an age key pair on a trusted workstation and retain the private key
offline:

```bash
age-keygen -o saathi-backup-age.key
age-keygen -y saathi-backup-age.key
```

Put only the printed `age1...` public recipient in `BACKUP_AGE_RECIPIENT` in
`.env.prod`. The private key never goes on the VM. Keep at least two controlled
offline copies; losing the private key makes encrypted backups unrecoverable.
Create a **private** OCI Object Storage bucket dedicated to encrypted backups.
Verify the Console's current Always Free eligibility and quota first; do not
enable paid storage/features or exceed the displayed allowance. Configure a
least-privilege OCI identity/customer-secret key for the bucket, then write its
S3-compatible settings to `/etc/rclone/rclone.conf`, owned by
`root:saathi-deploy` with mode 0640, using the example in
`docs/backup-policy.md`. Do not put that credential in GitHub or `.env.prod`.
Set `/etc/saathi/backup.env` from
`/opt/saathi/deploy/backup.env.example`, owner `root:saathi-deploy`, mode 0640,
with the dedicated
`oci:<bucket>/<prefix>` path. Configure the operations alert webhook as
`/etc/saathi/operations-alert.curl`, owner `root:saathi-deploy`, mode 0640.

After confirming the MySQL client/server version, CA identity verification,
OCI remote access, and all persistent Docker volumes, run
`sudo systemctl start saathi-backup.service`. Confirm the database, evidence,
Caddy data, and Caddy config encrypted artifacts uploaded and passed read-back
verification. Then `sudo systemctl enable --now saathi-backup.timer`. Daily
backups retain 35 days locally and offsite. Failure sends a sanitized webhook
notification if configured; otherwise inspect the local journal. Restore tests
are described in `docs/restore-procedure.md` and must use isolated targets.

If using GHCR packages with **public visibility**, no registry credential is
needed on the VM. GitHub packages are commonly private by default: after the
first CI publication, manually set package visibility to public if that is
acceptable. Otherwise configure a read-only `read:packages` credential on the
VM's Docker credential store; do not add it to GitHub Actions or `.env.prod`.

## 7. Configure GitHub Actions without cloud provisioning

The workflows only build/test containers and, when manually dispatched, copy
application deployment files over SSH. They do **not** call the OCI API or
provision infrastructure.

1. A pull request builds both ARM64 images and scans them with Trivy. A push to
   `main` builds multi-platform images, publishes SBOM/provenance attestations,
   scans the exact registry digests for `linux/arm64`, and fails on any
    Critical/High finding or scanner error. Trivy JSON, CycloneDX SBOMs, and a
    candidate manifest are retained as the `release-candidate` artifact for 90
    days. The image
   digests are candidates only when the complete CI run succeeds.
2. Protect `main`. In GitHub **Settings → Environments**, create `production`,
   restrict deployments to protected branches, add at least one required
    reviewer, and enable **Prevent self-review**. The workflow checks the
    protected-branch/reviewer rules and prevention of self-review, and fails
    closed if they are absent. GitHub Free/Pro/Team
   required-reviewer protection is limited to public repositories; if this
   repository's plan/visibility cannot provide it, stop and resolve that
   prerequisite rather than bypassing the gate.
3. Add environment variables `SERVER_HOST`, `SERVER_USER`, `SERVER_SSH_PORT`
   (normally `22`), and `PRODUCTION_URL` (for example
   `https://your-label.duckdns.org`).
4. Add only SSH deployment secrets: `SERVER_SSH_PRIVATE_KEY` for the deployment
   login and `SERVER_KNOWN_HOSTS` with the server's verified known-hosts line.
   Verify the server host-key fingerprint independently before saving it.
   Database, SMS, DuckDNS, truststore, and backup private-key values do not
   belong in GitHub.
  5. Ensure the deployment login has the `docker` and `saathi-deploy` groups,
     can read `/opt/saathi/.env.prod`, and can pull the GHCR images.
6. Configure and verify the server's offsite backup and failure alert before
   deploying an existing release; the production workflow intentionally fails
   closed if backup storage is unavailable. The first release skips backup
   because there is no prior application data or persistent volumes.
7. From a successful push-to-`main` CI run, copy its run ID and the exact
   backend/frontend `sha256:` digests from its `release-candidate` artifact.
   Use **Actions → Deploy production → Run workflow** and provide all three.
   The workflow verifies the run, source branch, manifest and exact digest pair,
    checks protected-branch/reviewer rules and prevention of self-review, then
    takes encrypted DB/evidence/Caddy backups for an existing release, deploys
    only those digest references, and tests the public origin.

The workflow's public smoke checks verify HTTPS frontend/API health, HTTP→HTTPS
redirect, secure HttpOnly session cookie, missing-CSRF rejection, and a
CSRF-protected validation response. GitHub CI and this workflow cannot perform
real user journeys without production test accounts and the configured SMS
provider; complete the manual checks below before announcing launch.

## 8. First deploy, rollback, and backup operations

Before first deploy, ensure the DB endpoint resolves privately and the OCI NSG
allows TCP 3306 only from `SaathiAppNSG`. Check that
`/opt/saathi/secrets/mysql-ca-truststore.p12` and `mysql-ca.pem` are readable by
the deployment group, then check `.env.prod` values carefully.

Release deployment must go through **Actions → Deploy production** so the
successful `main` run, retained reports, candidate manifest, exact digest pair,
and protected-environment approval are checked before SSH deployment.
`deploy/deploy.sh` is the host-side implementation invoked by that workflow;
it validates digest syntax and pins pulls to `image@sha256:...`, but it does
**not** independently verify GitHub run or scan-artifact provenance. Do not
invoke it directly with an arbitrary digest as a substitute for the workflow.
For routine inspection, use the Compose `ps` command from
[`docs/incident-response.md`](../docs/incident-response.md). For an approved
rollback, use the recorded previous digest pair:

For a failed application release:

```bash
cd /opt/saathi
./deploy/rollback.sh
```

Rollback restores the previous immutable image digest pair only. It does **not** reverse Flyway migrations
or restore database/filesystem state. Review migration compatibility before
deployment; do not roll back to an application version that cannot read the
current schema. Restore a database backup only as a separate, deliberate
recovery operation after assessing data loss.

For each release after the initial deployment, the workflow runs `backup.sh`
before changing images. It uses the
read-only DB account, verifies the MySQL client/server major.minor match,
requires TLS `VERIFY_IDENTITY` with the separately supplied CA PEM, encrypts
database/evidence/Caddy state with the age public key, uploads the set to the
dedicated OCI Object Storage prefix, and verifies it by reading it back. The
daily systemd timer uses the same path. Thirty-five-day retention runs only
after a verified upload. OCI's managed MySQL backup is an additional recovery
path, not a substitute for this tested offsite copy. The database and evidence
volume are archived while live; MySQL's consistent transaction dump does not
make file uploads and DB rows a single atomic snapshot. Schedule during a quiet
window or quiesce uploads when cross-resource point-in-time consistency is
required.

See `docs/backup-policy.md`, `docs/restore-procedure.md`,
`docs/monitoring.md`, `docs/incident-response.md`, and
`docs/production-maintenance.md` for operational procedures and the remaining
manual cloud configuration.

## 9. Production acceptance checklist

Do not call deployment successful until the configured **public URL** has been
tested. GitHub's manual deploy workflow checks the origin-level items; a human
must complete realistic application journeys with non-production test users
and the approved SMS provider:

- [ ] `https://<domain>/` and a representative HTML/CSS/JS asset return HTTP 200.
- [ ] `http://<domain>/` redirects to HTTPS; certificate is publicly trusted
      and hostname-valid.
- [ ] `/api/v1/health` returns `UP`; backend health passes with the managed DB
      connection and Flyway schema.
- [ ] `/api/v1/auth/csrf` sets `JSESSIONID` with `Secure`, `HttpOnly`, and
      `SameSite=Lax`; invalid/missing CSRF is rejected and a valid token passes
      the check.
- [ ] OTP provider endpoint, sender, and credentials are production-configured
      and verified before enabling real OTP. Do not expose development OTPs.
- [ ] Register a test worker, verify phone OTP, sign in, and complete worker
      profile/verification submission.
- [ ] Register a test employer, verify phone OTP, sign in, and post a test job.
- [ ] Sign in as worker, search the test job, and submit an application.
- [ ] Sign in as employer and confirm the application is visible/manageable.
- [ ] Sign in as admin and review the test worker/employer verification request.
- [ ] Confirm files remain private, backups are encrypted/off-host, and no
      MySQL/8080 endpoint is reachable from the public Internet.

Use only authorized test phone numbers and synthetic personal data. Remove
test accounts/data through supported application/database procedures after
acceptance.
