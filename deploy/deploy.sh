#!/usr/bin/env bash
set -euo pipefail

APP_DIR="/opt/saathi"
ENV_FILE="$APP_DIR/.env.prod"
COMPOSE_FILE="$APP_DIR/docker-compose.prod.yml"
CURRENT_FILE="$APP_DIR/.current-release"
PREVIOUS_FILE="$APP_DIR/.previous-release"

if [[ "$#" -ne 1 || ! "$1" =~ ^[0-9a-f]{40}$ ]]; then
  echo "Usage: $0 <40-character-lowercase-git-commit-sha>" >&2
  exit 2
fi
release_sha="$1"
notify_on_failure() {
  local status="$?"
  trap - EXIT
  if [[ "$status" -ne 0 && -x "$APP_DIR/deploy/notify-ops.sh" ]]; then
    "$APP_DIR/deploy/notify-ops.sh" deployment || true
  fi
  exit "$status"
}
trap notify_on_failure EXIT
if [[ ! -r "$ENV_FILE" || ! -r "$COMPOSE_FILE" || ! -r "$APP_DIR/deploy/Caddyfile" ]]; then
  echo "Production environment/configuration is missing under $APP_DIR." >&2
  exit 1
fi
if [[ ! -r "$APP_DIR/secrets/mysql-ca-truststore.p12" ]]; then
  echo "Missing /opt/saathi/secrets/mysql-ca-truststore.p12." >&2
  exit 1
fi

exec 9>/var/lock/saathi-deploy.lock
if ! flock -n 9; then
  echo "Another deployment or rollback is in progress." >&2
  exit 1
fi

cd "$APP_DIR"
export IMAGE_TAG="$release_sha"
compose=(docker compose --project-name saathi-prod --env-file "$ENV_FILE" -f "$COMPOSE_FILE")
"${compose[@]}" config --quiet
"${compose[@]}" pull backend caddy
"${compose[@]}" up -d --no-build

backend_id="$("${compose[@]}" ps -q backend)"
caddy_id="$("${compose[@]}" ps -q caddy)"
if [[ -z "$backend_id" || -z "$caddy_id" ]]; then
  echo "Compose did not create both expected services." >&2
  exit 1
fi

healthy=false
for _ in $(seq 1 240); do
  backend_state="$(docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}missing{{end}}' "$backend_id" 2>/dev/null || true)"
  caddy_state="$(docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}missing{{end}}' "$caddy_id" 2>/dev/null || true)"
  if [[ "$backend_state" == "healthy" && "$caddy_state" == "healthy" ]]; then
    healthy=true
    break
  fi
  if [[ "$backend_state" == "unhealthy" || "$caddy_state" == "unhealthy" ]]; then
    break
  fi
  sleep 2
done

if [[ "$healthy" != "true" ]]; then
  "${compose[@]}" ps
  "${compose[@]}" logs --tail=100 backend caddy >&2 || true
  echo "Release $release_sha did not become healthy. Run deploy/rollback.sh if a prior release exists." >&2
  exit 1
fi

if [[ -s "$CURRENT_FILE" ]]; then
  install -m 0640 "$CURRENT_FILE" "$PREVIOUS_FILE"
fi
printf '%s\n' "$release_sha" > "$CURRENT_FILE"
chmod 0640 "$CURRENT_FILE"
chgrp saathi-deploy "$CURRENT_FILE"
echo "Release $release_sha is healthy. Previous release: $(cat "$PREVIOUS_FILE" 2>/dev/null || echo none)."
