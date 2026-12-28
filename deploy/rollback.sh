#!/usr/bin/env bash
set -euo pipefail

APP_DIR="/opt/saathi"
PREVIOUS_FILE="$APP_DIR/.previous-release"
if [[ ! -r "$PREVIOUS_FILE" ]]; then
  echo "No previous successful release is recorded." >&2
  exit 1
fi

previous_sha="$(cat "$PREVIOUS_FILE")"
if [[ ! "$previous_sha" =~ ^[0-9a-f]{40}$ ]]; then
  echo "The recorded previous release is not a valid immutable Git SHA." >&2
  exit 1
fi

exec "$APP_DIR/deploy/deploy.sh" "$previous_sha"
