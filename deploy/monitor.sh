#!/usr/bin/env bash
set -euo pipefail

state_file="${MONITOR_STATE_FILE:-/run/saathi-monitor.state}"
incident_list=""
add_incident() {
  incident_list="${incident_list}${incident_list:+,}$1"
}
count_recent_event() {
  local container="$1" event="$2"
  docker logs --since 5m "$container" 2>/dev/null \
    | grep -cF "\"$event\"" || true
}
log_event() {
  logger --tag saathi-monitor -- "$1" 2>/dev/null || true
}

disk_pct="$(df -P /opt/saathi 2>/dev/null | awk 'NR == 2 {gsub(/%/, "", $5); print $5}')"
if [[ "$disk_pct" =~ ^[0-9]+$ ]] && (( disk_pct >= 85 )); then
  add_incident "disk_${disk_pct}pct"
fi

memory_pct="$(free -b | awk '/^Mem:/ {if ($2 > 0) printf "%d", (($2 - $7) * 100) / $2}')"
if [[ "$memory_pct" =~ ^[0-9]+$ ]] && (( memory_pct >= 90 )); then
  add_incident "memory_${memory_pct}pct"
fi

load_1="$(awk '{print $1}' /proc/loadavg)"
cpu_count="$(nproc)"
if awk -v load="$load_1" -v cpus="$cpu_count" 'BEGIN {exit !(load > cpus * 1.5)}'; then
  add_incident "cpu_load_high"
fi

if [[ -s /opt/saathi/.current-release ]]; then
  container_ids="$(docker ps -aq --filter label=com.docker.compose.project=saathi-prod)"
  found_backend=false
  found_caddy=false
  while IFS= read -r container_id; do
    [[ -n "$container_id" ]] || continue
    details="$(docker inspect --format '{{index .Config.Labels "com.docker.compose.service"}} {{.State.Status}} {{if .State.Health}}{{.State.Health.Status}}{{else}}none{{end}}' "$container_id" 2>/dev/null || true)"
    read -r service state health <<<"$details"
    [[ "$service" == backend ]] && found_backend=true
    [[ "$service" == caddy ]] && found_caddy=true
    if [[ "$state" != running || "$health" == unhealthy ]]; then
      add_incident "container_${service}_${state}_${health}"
    fi
    if [[ "$service" == backend && "$state" == running ]]; then
      login_failures="$(count_recent_event "$container_id" "auth.login.failure")"
      otp_failures="$(count_recent_event "$container_id" "auth.otp.verification.failure")"
      otp_throttles="$(count_recent_event "$container_id" "auth.otp.request.rate_limited")"
      otp_throttles="$((otp_throttles + $(count_recent_event "$container_id" "auth.otp.verification.rate_limited")))"
      api_errors="$(count_recent_event "$container_id" "api.error.server")"
      (( login_failures >= 10 )) && add_incident "auth_login_failures_high"
      (( otp_failures >= 20 || otp_throttles >= 5 )) && add_incident "otp_abuse_high"
      (( api_errors >= 10 )) && add_incident "api_server_errors_high"
    fi
  done <<<"$container_ids"
  [[ "$found_backend" == true ]] || add_incident "container_backend_missing"
  [[ "$found_caddy" == true ]] || add_incident "container_caddy_missing"
fi

previous=""
[[ -r "$state_file" ]] && previous="$(cat "$state_file")"
printf '%s\n' "$incident_list" > "${state_file}.tmp"
chmod 0600 "${state_file}.tmp"
mv -f "${state_file}.tmp" "$state_file"

if [[ -n "$incident_list" ]]; then
  log_event "level=warning event=host.threshold incident=$incident_list disk_percent=${disk_pct:-unknown} memory_percent=${memory_pct:-unknown} load_1m=${load_1:-unknown}"
  if [[ "$previous" != "$incident_list" ]]; then
    /opt/saathi/deploy/notify-ops.sh host || true
  fi
elif [[ -n "$previous" ]]; then
  log_event "level=info event=host.threshold.recovered"
else
  log_event "level=info event=host.health disk_percent=${disk_pct:-unknown} memory_percent=${memory_pct:-unknown} load_1m=${load_1:-unknown}"
fi
