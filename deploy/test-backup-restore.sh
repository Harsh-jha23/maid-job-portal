#!/usr/bin/env bash
set -euo pipefail
umask 077

MYSQL_TEST_IMAGE="${MYSQL_TEST_IMAGE:-mysql:8.4}"
AGE_TOOL_IMAGE="${AGE_TOOL_IMAGE:-alpine:3.23}"
[[ "$MYSQL_TEST_IMAGE" =~ ^mysql:[0-9]+\.[0-9]+(\.[0-9]+)?$ ]] || {
  echo "MYSQL_TEST_IMAGE must be a versioned official mysql image." >&2
  exit 2
}
for tool in docker gzip od tr tar; do
  command -v "$tool" >/dev/null || {
    echo "Required test tool is missing: $tool" >&2
    exit 1
  }
done
if command -v age >/dev/null && command -v age-keygen >/dev/null; then
  run_age() {
    command age "$@"
  }
  run_age_keygen() {
    command age-keygen "$@"
  }
else
  # Permit running the isolated test from a Docker-only admin workstation.
  run_age() {
    docker run --pull=missing --rm --interactive \
      --mount "type=bind,src=$work_dir,dst=/work" --workdir /work "$AGE_TOOL_IMAGE" \
      sh -ec 'apk add --no-cache age >/dev/null 2>&1; exec age "$@"' age-wrapper "$@"
  }
  run_age_keygen() {
    docker run --pull=missing --rm --interactive \
      --mount "type=bind,src=$work_dir,dst=/work" --workdir /work "$AGE_TOOL_IMAGE" \
      sh -ec 'apk add --no-cache age >/dev/null 2>&1; exec age-keygen "$@"' age-keygen-wrapper "$@"
  }
fi

suffix="$$-${RANDOM}"
network="saathi-restore-test-$suffix"
source_name="saathi-restore-source-$suffix"
target_name="saathi-restore-target-$suffix"
source_id=""
target_id=""
network_created=false
work_dir="$(mktemp -d)"
cleanup() {
  [[ -n "$source_id" ]] && docker rm --force --volumes "$source_id" >/dev/null 2>&1 || true
  [[ -n "$target_id" ]] && docker rm --force --volumes "$target_id" >/dev/null 2>&1 || true
  [[ "$network_created" == true ]] && docker network rm "$network" >/dev/null 2>&1 || true
  rm -rf -- "$work_dir"
}
trap cleanup EXIT

if docker inspect "$source_name" >/dev/null 2>&1 || docker inspect "$target_name" >/dev/null 2>&1; then
  echo "A generated isolated restore-test container name is already in use; refusing to remove it." >&2
  exit 1
fi

docker pull "$MYSQL_TEST_IMAGE" >/dev/null
docker network create "$network" >/dev/null
network_created=true
test_password="$(od -An -N24 -tx1 /dev/urandom | tr -d ' \n')"
source_id="$(docker run --detach --network "$network" --name "$source_name" \
  --env MYSQL_ROOT_PASSWORD="$test_password" "$MYSQL_TEST_IMAGE")"
target_id="$(docker run --detach --network "$network" --name "$target_name" \
  --env MYSQL_ROOT_PASSWORD="$test_password" "$MYSQL_TEST_IMAGE")"

wait_for_mysql() {
  local container="$1"
  for _ in $(seq 1 90); do
    if docker exec --env MYSQL_PWD="$test_password" "$container" \
      mysqladmin --user=root --host=127.0.0.1 --silent ping >/dev/null 2>&1; then
      return 0
    fi
    sleep 2
  done
  echo "Isolated MySQL test container did not become ready." >&2
  return 1
}
wait_for_mysql "$source_id"
wait_for_mysql "$target_id"

docker exec --interactive --env MYSQL_PWD="$test_password" "$source_id" \
  mysql --user=root <<'SQL'
CREATE DATABASE recovery_test CHARACTER SET utf8mb4;
CREATE TABLE recovery_test.restore_sentinel (
    id INT PRIMARY KEY,
    marker VARCHAR(32) NOT NULL
);
INSERT INTO recovery_test.restore_sentinel (id, marker) VALUES (1, 'restore-ok');
SQL

cd "$work_dir"
identity="test-age-identity.txt"
run_age_keygen -o "$identity" >/dev/null 2>&1
recipient="$(run_age_keygen -y "$identity")"
archive="isolated-test-database.sql.gz.age"
docker exec --env MYSQL_PWD="$test_password" "$source_id" \
  mysqldump --user=root --single-transaction --skip-lock-tables \
    --no-tablespaces --set-gtid-purged=OFF --databases recovery_test \
  | gzip -c | run_age -r "$recipient" > "$work_dir/$archive"
[[ -s "$work_dir/$archive" ]] || {
  echo "The isolated test backup artifact is empty." >&2
  exit 1
}
run_age -d -i "$identity" "$archive" | gzip --test
run_age -d -i "$identity" "$archive" | gzip --decompress \
  | docker exec --interactive --env MYSQL_PWD="$test_password" "$target_id" \
      mysql --user=root

mkdir -p "$work_dir/synthetic-evidence" "$work_dir/synthetic-caddy"
printf 'evidence-sentinel\n' > "$work_dir/synthetic-evidence/sentinel.txt"
printf 'caddy-state-sentinel\n' > "$work_dir/synthetic-caddy/sentinel.txt"
tar -czf - -C "$work_dir/synthetic-evidence" . \
  | run_age -r "$recipient" > "$work_dir/evidence.tar.gz.age"
tar -czf - -C "$work_dir/synthetic-caddy" . \
  | run_age -r "$recipient" > "$work_dir/caddy-data.tar.gz.age"
mkdir "$work_dir/restored-evidence" "$work_dir/restored-caddy"
run_age -d -i "$identity" evidence.tar.gz.age \
  | tar -xzf - -C "$work_dir/restored-evidence"
run_age -d -i "$identity" caddy-data.tar.gz.age \
  | tar -xzf - -C "$work_dir/restored-caddy"
grep -Fxq 'evidence-sentinel' "$work_dir/restored-evidence/sentinel.txt"
grep -Fxq 'caddy-state-sentinel' "$work_dir/restored-caddy/sentinel.txt"

restored_count="$(
  docker exec --env MYSQL_PWD="$test_password" "$target_id" \
    mysql --user=root --batch --skip-column-names \
      --execute="SELECT COUNT(*) FROM recovery_test.restore_sentinel WHERE marker = 'restore-ok'"
)"
[[ "$restored_count" == "1" ]] || {
  echo "The isolated restore did not contain the expected sentinel row." >&2
  exit 1
}

echo "Isolated database, evidence, and Caddy backup/age restore test passed. Disposable containers, anonymous volumes, private network, and synthetic files will be removed."
