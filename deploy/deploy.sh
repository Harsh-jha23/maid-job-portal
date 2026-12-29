#!/usr/bin/env bash
set -euo pipefail

APP_DIR="/opt/saathi"
ENV_FILE="$APP_DIR/.env.prod"
COMPOSE_FILE="$APP_DIR/docker-compose.prod.yml"
CURRENT_FILE="$APP_DIR/.current-release"
PREVIOUS_FILE="$APP_DIR/.previous-release"

if [[ "$#" -ne 3 || ! "$1" =~ ^sha256:[0-9a-f]{64}$ || ! "$2" =~ ^sha256:[0-9a-f]{64}$ \
   || ! "$3" =~ ^ghcr\.io/[a-z0-9._-]+/[a-z0-9._/-]+$ ]]; then
  echo "Usage: $0 <backend sha256 digest> <frontend sha256 digest> <ghcr image namespace>" >&2
  exit 2
fi
backend_digest="$1"
frontend_digest="$2"
image_namespace="$3"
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
export GHCR_IMAGE_NAMESPACE="$image_namespace"
export BACKEND_DIGEST="$backend_digest"
export FRONTEND_DIGEST="$frontend_digest"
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
  echo "Release backend=$backend_digest frontend=$frontend_digest did not become healthy. Run deploy/rollback.sh if a prior release exists." >&2
  exit 1
fi

if [[ -s "$CURRENT_FILE" ]]; then
  install -m 0640 "$CURRENT_FILE" "$PREVIOUS_FILE"
fi
release_tmp="$(mktemp "$APP_DIR/.current-release.XXXXXX")"
printf 'GHCR_IMAGE_NAMESPACE=%s\nBACKEND_DIGEST=%s\nFRONTEND_DIGEST=%s\n' \
  "$image_namespace" "$backend_digest" "$frontend_digest" > "$release_tmp"
chmod 0640 "$release_tmp"
chgrp saathi-deploy "$release_tmp"
mv -f "$release_tmp" "$CURRENT_FILE"
echo "Release backend=$backend_digest frontend=$frontend_digest is healthy. Previous release: $(cat "$PREVIOUS_FILE" 2>/dev/null || echo none)."
