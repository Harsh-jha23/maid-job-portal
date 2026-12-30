#!/usr/bin/env bash
set -euo pipefail

kind="${1:-}"
case "$kind" in
  backup)
    message='Saathi production encrypted backup failed. Inspect the server journal; no secrets are included in this alert.'
    ;;
  deployment)
    message='Saathi production deployment failed. Inspect the GitHub Actions run and server journal; no secrets are included in this alert.'
    ;;
  host)
    message='Saathi production host, container, authentication, OTP, or API-error threshold was crossed. Inspect the server journal and monitoring status.'
    ;;
  *)
    echo "Usage: $0 backup|deployment|host" >&2
    exit 2
    ;;
esac

config="${OPERATIONS_ALERT_CONFIG:-/etc/saathi/operations-alert.curl}"
if [[ ! -r "$config" ]]; then
  echo "Operations alert endpoint is not configured; inspect the local journal."
  exit 0
fi

payload="$(MESSAGE="$message" python3 -c 'import json, os; print(json.dumps({"text": os.environ["MESSAGE"]}))')"
if ! curl --config "$config" \
  --request POST \
  --header 'Content-Type: application/json' \
  --data-binary "$payload" \
  --connect-timeout 5 --max-time 10 \
  --fail --silent --show-error >/dev/null 2>&1; then
  echo "Operations alert delivery failed; inspect the notifier service journal."
  exit 1
fi
echo "Operations alert delivered for $kind."
