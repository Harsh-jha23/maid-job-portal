#!/usr/bin/env bash
set -euo pipefail

: "${DUCKDNS_DOMAIN:?Set DUCKDNS_DOMAIN in /etc/saathi/duckdns.env}"
: "${DUCKDNS_TOKEN:?Set DUCKDNS_TOKEN in /etc/saathi/duckdns.env}"

if [[ ! "$DUCKDNS_DOMAIN" =~ ^[a-z0-9-]+$ ]]; then
  echo "DUCKDNS_DOMAIN must be the DuckDNS label only (without .duckdns.org)." >&2
  exit 2
fi
if [[ ! "$DUCKDNS_TOKEN" =~ ^[A-Za-z0-9-]+$ ]]; then
  echo "DUCKDNS_TOKEN has an unexpected format." >&2
  exit 2
fi

config="$(mktemp)"
trap 'rm -f "$config"' EXIT
chmod 600 "$config"
printf 'url = "https://www.duckdns.org/update?domains=%s&token=%s&ip="\n' \
  "$DUCKDNS_DOMAIN" "$DUCKDNS_TOKEN" > "$config"

response="$(curl --config "$config" --fail --silent --show-error)"
if [[ "$response" != "OK" ]]; then
  echo "DuckDNS update did not return OK." >&2
  exit 1
fi
echo "DuckDNS address update succeeded."
