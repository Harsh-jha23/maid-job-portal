# Production backup policy

## Scope and recovery objectives

- Run one encrypted full MySQL logical dump every day (UTC 02:15, with up to
  15 minutes of timer jitter).
- Back up the private identity-evidence Docker volume and Caddy's persistent
  certificate/configuration volumes in the same backup set.
- Keep at least 35 days of encrypted backup sets in local protected storage and
  in a dedicated private OCI Object Storage bucket/prefix.
- Target: recovery point objective (RPO) 24 hours; recovery time objective (RTO)
  is an operator-led restore and depends on OCI database provisioning. These are
  targets, not an SLA.
- OCI managed-database backups remain an additional recovery path, not the only
  copy.

## Encryption, access, and storage

`deploy/backup.sh` uses the MySQL client image selected in server-only
`.env.prod` to stream `mysqldump` through gzip and `age` directly to encrypted
files. Evidence and Caddy volumes are streamed through `tar` and `age`. Plaintext
dumps and archives are never written to disk. The server has only the age public
recipient. Keep the matching age identity offline in at least two controlled
administrator-held copies; losing it makes all age-encrypted backups
unrecoverable.

The script uploads the encrypted set to a dedicated OCI Object Storage bucket
prefix over TLS, reads it back for checksum/content verification, then applies
35-day local and offsite retention. Upload or verification failure leaves the
local encrypted set in place and fails the systemd unit. MySQL credentials are
read from `/opt/saathi/.env.prod` into a temporary mode-0600 MySQL option file;
they are not command-line arguments or log output. The backup DB user is
read-only and schema-scoped. The rclone S3 credential is held in
`/etc/rclone/rclone.conf`; the remote path is in `/etc/saathi/backup.env`.

Create a **private** bucket dedicated to these backups. Confirm the current
Always Free eligibility, included quota, and region in the OCI Console before
creating it; do not enable paid features or exceed the displayed allowance.
Use a dedicated OCI identity/group with bucket-scoped object access where
available. Do not grant public access. The local administrator group
(`saathi-deploy`) can read local artifacts and the server-side backup config;
Docker membership is privileged and should be limited to authorized operators.

OCI Object Storage S3-compatible endpoint format:

```ini
[oci]
type = s3
provider = Other
env_auth = false
access_key_id = <OCI customer-secret-key access key>
secret_access_key = <OCI customer-secret-key secret>
region = <OCI region identifier>
endpoint = https://<namespace>.compat.objectstorage.<region>.oci.customer-oci.com
force_path_style = true
acl = private
```

Install this as `/etc/rclone/rclone.conf`, owned by `root:saathi-deploy`, mode
`0640`. Create `/etc/saathi/backup.env` from `deploy/backup.env.example`, owned
by `root:saathi-deploy`, mode `0640`, and set the dedicated path, for example
`oci:saathi-production-backups/domestic-worker-portal`. The bucket itself must
already exist. Do not put an OCI secret key in `.env.prod`, GitHub, a script, or
the repository. Test the remote with `rclone lsd` as an authorized administrator
before enabling the timer. Verify projected 35-day backup size will fit the
displayed Always Free quota; if it will not, stop and get an approved revised
retention/storage plan rather than accepting paid usage.

## Scheduling, verification, alerts, and retention

Install the provided `saathi-backup.service` and `saathi-backup.timer` units.
After the OCI remote and all secrets are configured and a manual run succeeds,
enable the schedule:

```bash
sudo systemctl daemon-reload
sudo systemctl start saathi-backup.service
sudo systemctl status saathi-backup.service
sudo systemctl enable --now saathi-backup.timer
sudo systemctl list-timers saathi-backup.timer
sudo journalctl -u saathi-backup.service --since today
```

The systemd timer is persistent and catches up after host downtime. The backup
script verifies the MySQL client and server `major.minor` versions before
dumping, then verifies each uploaded object by reading it back. It refuses to
create missing application-volume backups as empty archives. Each set includes
database, evidence, Caddy data, and Caddy config encrypted artifacts.

Configure an HTTPS operations webhook by copying
`deploy/operations-alert.curl.example` to
`/etc/saathi/operations-alert.curl`, replacing the URL, then setting owner
`root:saathi-deploy` and mode `0640`. The file is a bearer secret. A failed
backup invokes the notification unit; its message contains no credentials or
backup content. Without the webhook, failures remain visible in the local
systemd journal, but no external alert is sent.

Retention runs only after a successful upload and read-back verification. It
deletes encrypted `*.age` objects older than 35 days under the dedicated prefix
and local encrypted artifacts older than the same threshold. Never reuse that
bucket prefix for unrelated data. Review remote lifecycle/versioning settings
to avoid unexpected additional storage charges; confirm all limits in the
Console.

## Restore-test cadence

- Run `deploy/test-backup-restore.sh` after initial setup and quarterly. Set
  `MYSQL_TEST_IMAGE=mysql:X.Y` when the selected test version is not 8.4. This
  exercise uses the same client/server image and creates a private Docker
  network with disposable MySQL containers. It encrypts a
  synthetic sentinel database, decrypts it, restores into the second isolated
  container, checks the sentinel, then removes only those created test
  containers, anonymous volumes, network, and synthetic files.
- Quarterly, select a recent **production backup copy** and conduct the
  isolated restore procedure in `docs/restore-procedure.md` using a separate
  disposable database system or isolated MySQL container. Never point a test
  restore at the production schema or production endpoint.
- Record date, backup set identifier, versions, checksum/restore result, elapsed
  time, and operator in a restricted operations log. Do not record user data.
