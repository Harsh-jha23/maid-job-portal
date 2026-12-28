#!/usr/bin/env bash
set -euo pipefail
umask 077

APP_DIR="${APP_DIR:-/opt/saathi}"
ENV_FILE="${ENV_FILE:-$APP_DIR/.env.prod}"
BACKUP_DIR="${BACKUP_DIR:-$APP_DIR/backups}"
MYSQL_CA_FILE="${MYSQL_CA_FILE:-$APP_DIR/secrets/mysql-ca.pem}"
RCLONE_CONFIG="${RCLONE_CONFIG:-/etc/rclone/rclone.conf}"
BACKUP_ENV="${BACKUP_ENV:-/etc/saathi/backup.env}"
RETENTION_DAYS=35

fail() {
  echo "Backup failed: $1" >&2
  exit 1
}

work_dir=""
notify_script="${APP_DIR}/deploy/notify-ops.sh"
cleanup_and_alert() {
  local status="$?"
  trap - EXIT
  if [[ -n "$work_dir" && -d "$work_dir" ]]; then
    rm -rf -- "$work_dir"
  fi
  # systemd's OnFailure unit handles scheduled-service failures.
  if [[ "$status" -ne 0 && -z "${INVOCATION_ID:-}" && -x "$notify_script" ]]; then
    "$notify_script" backup || true
  fi
  exit "$status"
}
trap cleanup_and_alert EXIT

dotenv_value() {
  local file="$1" key="$2"
  awk -v key="$key" '
    index($0, key "=") == 1 {
      value = substr($0, length(key) + 2)
      count++
    }
    END {
      if (count != 1) exit 1
      print value
    }
  ' "$file"
}

assert_restricted_file() {
  local file="$1" label="$2" metadata owner mode
  metadata="$(stat -c '%u:%a' "$file")" || fail "$label permissions could not be checked."
  owner="${metadata%%:*}"
  mode="${metadata##*:}"
  [[ "$owner" == 0 && ( "$mode" == 600 || "$mode" == 640 ) ]] \
    || fail "$label must be root-owned with mode 0600 or 0640."
}

[[ -r "$ENV_FILE" && -r "$MYSQL_CA_FILE" ]] \
  || fail "production environment or MySQL CA file is unavailable."
[[ -r "$BACKUP_ENV" && -r "$RCLONE_CONFIG" ]] \
  || fail "offsite storage is not configured."
assert_restricted_file "$ENV_FILE" ".env.prod"
assert_restricted_file "$BACKUP_ENV" "backup.env"
assert_restricted_file "$RCLONE_CONFIG" "rclone config"
command -v age >/dev/null && command -v rclone >/dev/null \
  || fail "age or rclone is not installed."

db_host="$(dotenv_value "$ENV_FILE" DB_HOST)" || fail "DB_HOST is missing or duplicated."
db_port="$(dotenv_value "$ENV_FILE" DB_PORT)" || fail "DB_PORT is missing or duplicated."
db_name="$(dotenv_value "$ENV_FILE" DB_NAME)" || fail "DB_NAME is missing or duplicated."
backup_user="$(dotenv_value "$ENV_FILE" BACKUP_DB_USERNAME)" || fail "backup account name is missing or duplicated."
backup_password="$(dotenv_value "$ENV_FILE" BACKUP_DB_PASSWORD)" || fail "backup account password is missing or duplicated."
age_recipient="$(dotenv_value "$ENV_FILE" BACKUP_AGE_RECIPIENT)" || fail "age recipient is missing or duplicated."
mysql_client_image="$(dotenv_value "$ENV_FILE" MYSQL_CLIENT_IMAGE)" || fail "MYSQL_CLIENT_IMAGE is missing or duplicated."

[[ "$db_host" =~ ^[A-Za-z0-9.-]+$ ]] || fail "DB_HOST is invalid."
[[ "$db_port" =~ ^[0-9]{1,5}$ ]] || fail "DB_PORT is invalid."
[[ "$db_name" =~ ^[A-Za-z0-9_]+$ ]] || fail "DB_NAME is invalid."
[[ "$backup_user" =~ ^[A-Za-z0-9_]+$ ]] || fail "backup account name is invalid."
[[ "$backup_password" =~ ^[A-Fa-f0-9]{32,}$ ]] || fail "backup account password must be at least 32 hexadecimal characters."
[[ "$age_recipient" =~ ^age1[0-9a-z]+$ ]] || fail "age recipient is invalid."
[[ "$mysql_client_image" =~ ^mysql:([0-9]+\.[0-9]+)(\.[0-9]+)?$ ]] \
  || fail "MYSQL_CLIENT_IMAGE must be a versioned official mysql image such as mysql:8.4."
client_series="${BASH_REMATCH[1]}"

backup_remote="$(dotenv_value "$BACKUP_ENV" BACKUP_REMOTE)" \
  || fail "BACKUP_REMOTE is missing or duplicated."
# The separate config contains only the remote name/path, not access keys.
# Credentials are held in an admin-group-readable rclone config.
[[ "$backup_remote" =~ ^oci:[A-Za-z0-9._-]+(/[A-Za-z0-9._-]+)*$ ]] \
  || fail "BACKUP_REMOTE must be a dedicated OCI bucket and prefix (oci:bucket/prefix)."
[[ "$backup_remote" != *"/../"* && "$backup_remote" != *"/.." ]] \
  || fail "BACKUP_REMOTE must not contain parent-directory segments."
[[ "$RETENTION_DAYS" =~ ^[0-9]+$ && "$RETENTION_DAYS" -ge 7 ]] \
  || fail "retention must be at least 7 days."

mkdir -p "$BACKUP_DIR"
chmod 2770 "$BACKUP_DIR"
exec 9>"$BACKUP_DIR/.backup.lock"
flock 9

stamp="$(date -u +%Y%m%dT%H%M%SZ)"
work_dir="$(mktemp -d "$BACKUP_DIR/.backup-${stamp}.XXXXXX")"

client_file="$work_dir/mysql-client.cnf"
{
  printf '[client]\n'
  printf 'host=%s\n' "$db_host"
  printf 'port=%s\n' "$db_port"
  printf 'user=%s\n' "$backup_user"
  printf 'password=%s\n' "$backup_password"
  printf 'ssl-mode=VERIFY_IDENTITY\n'
  printf 'ssl-ca=/run/secrets/mysql-ca.pem\n'
} > "$client_file"
chmod 0600 "$client_file"

docker image inspect "$mysql_client_image" >/dev/null 2>&1 \
  || docker pull "$mysql_client_image" >/dev/null \
  || fail "the configured MySQL client image could not be pulled."

server_series="$(
  docker run --rm \
    --mount "type=bind,src=$client_file,dst=/run/secrets/mysql-client.cnf,readonly" \
    --mount "type=bind,src=$MYSQL_CA_FILE,dst=/run/secrets/mysql-ca.pem,readonly" \
    "$mysql_client_image" sh -ec '
      server_version="$(mysql --defaults-extra-file=/run/secrets/mysql-client.cnf \
        --batch --skip-column-names -e "SELECT VERSION()")"
      server_series="$(printf "%s\n" "$server_version" | sed -E "s/^([0-9]+\.[0-9]+).*/\1/")"
      dump_version="$(mysqldump --version | sed -E "s/.*Ver ([0-9]+\.[0-9]+)(\.[0-9]+)?.*/\1/")"
      dump_series="$(printf "%s\n" "$dump_version" | sed -E "s/^([0-9]+\.[0-9]+).*/\1/")"
      [ "$server_series" = "$dump_series" ]
      printf "%s\n" "$server_series"
    '
)" || fail "could not verify the private database connection or the MySQL dump-client version."
[[ "$server_series" == "$client_series" ]] \
  || fail "configured MySQL client and deployed database major.minor versions do not match."

set -o pipefail
docker run --rm \
  --env DB_NAME="$db_name" \
  --mount "type=bind,src=$client_file,dst=/run/secrets/mysql-client.cnf,readonly" \
  --mount "type=bind,src=$MYSQL_CA_FILE,dst=/run/secrets/mysql-ca.pem,readonly" \
  "$mysql_client_image" sh -ec '
    exec mysqldump \
      --defaults-extra-file=/run/secrets/mysql-client.cnf \
      --single-transaction --skip-lock-tables --no-tablespaces \
      --set-gtid-purged=OFF --hex-blob --default-character-set=utf8mb4 \
      "$DB_NAME"
  ' | gzip -c | age -r "$age_recipient" > "$work_dir/database.sql.gz.age"

for volume in saathi-prod-evidence-data saathi-prod-caddy-data saathi-prod-caddy-config; do
  docker volume inspect "$volume" >/dev/null 2>&1 \
    || fail "expected application volume $volume is missing; refusing to create an empty backup."
done
docker run --rm \
  --mount type=volume,source=saathi-prod-evidence-data,target=/data,readonly \
  busybox:1.36 tar -czf - -C /data . \
  | age -r "$age_recipient" > "$work_dir/evidence.tar.gz.age"
docker run --rm \
  --mount type=volume,source=saathi-prod-caddy-data,target=/data,readonly \
  busybox:1.36 tar -czf - -C /data . \
  | age -r "$age_recipient" > "$work_dir/caddy-data.tar.gz.age"
docker run --rm \
  --mount type=volume,source=saathi-prod-caddy-config,target=/data,readonly \
  busybox:1.36 tar -czf - -C /data . \
  | age -r "$age_recipient" > "$work_dir/caddy-config.tar.gz.age"

for artifact in "$work_dir"/*.age; do
  [[ -s "$artifact" ]] || fail "a backup artifact is empty."
done

final_dir="$BACKUP_DIR/$stamp"
mkdir -m 2770 "$final_dir"
chgrp saathi-deploy "$final_dir"
for artifact in "$work_dir"/*.age; do
  cp -- "$artifact" "$final_dir/$(basename "$artifact")"
  chgrp saathi-deploy "$final_dir/$(basename "$artifact")"
  chmod 0640 "$final_dir/$(basename "$artifact")"
done

remote_dir="$backup_remote/$stamp"
rclone --config "$RCLONE_CONFIG" copy --immutable --quiet "$final_dir" "$remote_dir" \
  || fail "encrypted artifacts could not be uploaded offsite; the local encrypted set was retained."
rclone --config "$RCLONE_CONFIG" check --download --quiet "$final_dir" "$remote_dir" \
  || fail "offsite verification failed; the local encrypted set was retained."

# Retention applies only inside the dedicated bucket prefix and to encrypted files.
rclone --config "$RCLONE_CONFIG" delete "$backup_remote" \
  --min-age "${RETENTION_DAYS}d" --include "*.age" --quiet \
  || fail "offsite retention cleanup failed after a verified upload."
find "$BACKUP_DIR" -mindepth 2 -maxdepth 2 -type f -name '*.age' \
  -mtime "+$RETENTION_DAYS" -delete
find "$BACKUP_DIR" -mindepth 1 -maxdepth 1 -type d -empty -delete

echo "Encrypted database, evidence, and Caddy backups were uploaded and verified for $stamp."
