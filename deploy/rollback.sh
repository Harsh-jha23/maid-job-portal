#!/usr/bin/env bash
set -euo pipefail

APP_DIR="/opt/saathi"
PREVIOUS_FILE="$APP_DIR/.previous-release"
if [[ ! -r "$PREVIOUS_FILE" ]]; then
  echo "No previous successful release is recorded." >&2
  exit 1
fi

previous_namespace="$(sed -n 's/^GHCR_IMAGE_NAMESPACE=//p' "$PREVIOUS_FILE")"
previous_backend="$(sed -n 's/^BACKEND_DIGEST=//p' "$PREVIOUS_FILE")"
previous_frontend="$(sed -n 's/^FRONTEND_DIGEST=//p' "$PREVIOUS_FILE")"
if [[ ! "$previous_backend" =~ ^sha256:[0-9a-f]{64}$ || ! "$previous_frontend" =~ ^sha256:[0-9a-f]{64}$ \
   || ! "$previous_namespace" =~ ^ghcr\.io/[a-z0-9._-]+/[a-z0-9._/-]+$ ]]; then
  echo "The recorded previous release is not a valid pair of immutable image digests." >&2
  exit 1
fi

exec "$APP_DIR/deploy/deploy.sh" "$previous_backend" "$previous_frontend" "$previous_namespace"
