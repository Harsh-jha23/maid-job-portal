# Production backup restoration procedure

Restores can overwrite data. Use a second operator for approval where possible.
Do not run restore commands against the production endpoint during a restore
test. The quarterly restore test is isolated and must never overwrite
production data.

## 1. Select and validate a backup set

1. Open a maintenance/incident record and identify the target environment.
2. Locate a complete, verified UTC backup directory in the private OCI bucket
   or `/opt/saathi/backups`. It must contain:
   `database.sql.gz.age`, `evidence.tar.gz.age`, `caddy-data.tar.gz.age`, and
   `caddy-config.tar.gz.age`.
3. Use a trusted recovery workstation. Retrieve the set with the authorized
   OCI identity or transfer it from the server through an approved encrypted
   channel. Do not copy the age private identity to the production VM.
4. Check encrypted-file sizes and SHA-256 values against any separately
   recorded values. A valid age decryption is also an integrity check.
5. Obtain the offline age identity from controlled key custody. Verify its
   fingerprint/owner before use. Do not place it in Git, GitHub, shell history,
   or a shared temp directory.

## 2. Restore to an isolated target first

The target must be a **new disposable MySQL instance/schema**, with network
access restricted to the recovery operator. Match the database's MySQL
`major.minor` version to the recorded production version. Do not use the
production HeatWave hostname, production schema, or production DB credentials.
An isolated local container can be used for a test when its image version
matches:

```bash
docker network create saathi-restore-review
docker run -d --name saathi-restore-review-db \
  --network saathi-restore-review \
  --mount type=bind,src=/secure/restore-client.cnf,dst=/run/secrets/restore-client.cnf,readonly \
  -e MYSQL_ROOT_PASSWORD='<fresh temporary password>' mysql:8.4
```

Keep the temporary password out of shell history in a real exercise; use a
protected option file. Wait until `mysqladmin ping` succeeds, then create the
empty restore schema (or use a dump created with `--databases`, which creates
it). Never mount production volumes or publish a database port.

Decrypt and inspect the SQL stream before importing. Run the import only against
the isolated target:

```bash
age -d -i /secure/offline/saathi-backup-age.key \
  database.sql.gz.age | gzip -t

age -d -i /secure/offline/saathi-backup-age.key \
  database.sql.gz.age | gzip -dc \
  | docker exec -i saathi-restore-review-db \
      mysql --defaults-extra-file=/run/secrets/restore-client.cnf
```

The actual production dump is a single-schema dump whose database/schema must be
created on the target before import. Use a temporary, mode-0600 MySQL client
option file for restore credentials; never pass a password as a command-line
argument. The container command above assumes that option file has been
prepared securely. The example uses a `--databases` dump only for the synthetic isolated
restore test; follow the dump format's schema behavior for the selected backup.

For private evidence and Caddy state, decrypt each tar archive to a protected
temporary location and inspect its contents before extraction. Restore evidence
only to a fresh, isolated volume. Do not import production TLS private keys into
a test host that is not controlled to the same security standard. Prefer
re-issuing test TLS certificates. Caddy configuration is source-controlled and
can be redeployed from the approved release.

## 3. Validate, record, and clean up

- Verify tables, migration history, expected row counts, and application
  startup/health using synthetic or approved test accounts. Do not copy or
  display personal records during the test.
- Record the backup timestamp, DB client/server version, checksum/decryption
  result, restore result, duration, and operator in a restricted log.
- Remove the disposable database, network, temporary decrypted files, and
  temporary credentials. Confirm only the test resources created for this
  exercise were removed.
- Keep the offline age identity in its original controlled storage.

## 4. Production recovery

Production recovery is an incident command, not a periodic test. Obtain explicit
incident-owner approval, identify the correct restore point and acceptable data
loss, preserve the current production state where possible, and restore first
to a newly provisioned/replacement DB. Validate privately, then coordinate a
planned cutover and public flow checks. OCI provisioning, private networking,
DNS/TLS, and user communication require authorized operators and are not
automated by these scripts. Never overwrite the only production database as an
initial recovery experiment.

## Disposable smoke test

Run `deploy/test-backup-restore.sh` on an administrator workstation with Docker
and age installed. It generates an ephemeral age identity and synthetic row,
uses two temporary MySQL containers on a private Docker network with no
published ports, verifies decryption and restore (including synthetic evidence
and Caddy archives), and cleans up its own containers, anonymous volumes,
network, and files. It does not read `.env.prod`, the OCI endpoint, or any
production backup.
