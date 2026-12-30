#!/usr/bin/env bash
set -euo pipefail

if [[ "${EUID}" -ne 0 ]]; then
  echo "Run with sudo, for example: sudo env SSH_CONNECTION=\"\$SSH_CONNECTION\" $0 203.0.113.10/32" >&2
  exit 1
fi
if [[ "$#" -ne 1 ]]; then
  echo "Usage: sudo env SSH_CONNECTION=\"\$SSH_CONNECTION\" $0 TRUSTED_SSH_CIDR" >&2
  exit 2
fi
if [[ -z "${SUDO_USER:-}" || "$SUDO_USER" == "root" ]]; then
  echo "Run through sudo from the non-root Ubuntu login that will deploy the app." >&2
  exit 2
fi

trusted_ssh_cidr="$1"
ssh_client_ip="${SSH_CONNECTION%% *}"
if [[ -z "$ssh_client_ip" ]]; then
  echo "SSH_CONNECTION is unavailable; refusing to alter the firewall without verifying your current SSH source." >&2
  exit 2
fi
python3 - "$trusted_ssh_cidr" "$ssh_client_ip" <<'PY'
import ipaddress
import sys

try:
    network = ipaddress.ip_network(sys.argv[1], strict=False)
    client = ipaddress.ip_address(sys.argv[2])
except ValueError as error:
    raise SystemExit(f"Invalid SSH CIDR or current SSH source: {error}")
if network.prefixlen == 0:
    raise SystemExit("A world-open SSH CIDR is not allowed.")
if client not in network:
    raise SystemExit(f"Current SSH source {client} is not inside {network}; refusing to risk lockout.")
PY

if [[ ! -r /etc/os-release ]]; then
  echo "Cannot identify the operating system." >&2
  exit 1
fi
# shellcheck disable=SC1091
source /etc/os-release
if [[ "${ID:-}" != "ubuntu" || "${VERSION_ID:-}" != "24.04" ]]; then
  echo "This script is for Ubuntu 24.04 LTS ARM64; detected ${PRETTY_NAME:-unknown}." >&2
  exit 1
fi
if [[ "$(dpkg --print-architecture)" != "arm64" ]]; then
  echo "Expected ARM64 Ubuntu (dpkg architecture arm64)." >&2
  exit 1
fi
if ufw status 2>/dev/null | grep -q '^Status: active'; then
  echo "UFW is already active. Inspect its rules manually before running this setup script." >&2
  exit 1
fi

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
login_user="$SUDO_USER"

apt-get update
DEBIAN_FRONTEND=noninteractive apt-get install -y \
  age ca-certificates curl gnupg rclone ufw unattended-upgrades
if ufw status numbered | grep -q '^\[[0-9][0-9]*\]'; then
  echo "UFW already has configured rules. Review them instead of appending rules blindly." >&2
  exit 1
fi

install -m 0755 -d /etc/apt/keyrings
curl -fsSL https://download.docker.com/linux/ubuntu/gpg \
  -o /etc/apt/keyrings/docker.asc
chmod a+r /etc/apt/keyrings/docker.asc
cat > /etc/apt/sources.list.d/docker.sources <<EOF
Types: deb
URIs: https://download.docker.com/linux/ubuntu
Suites: ${UBUNTU_CODENAME:-$VERSION_CODENAME}
Components: stable
Architectures: arm64
Signed-By: /etc/apt/keyrings/docker.asc
EOF
apt-get update
DEBIAN_FRONTEND=noninteractive apt-get install -y \
  docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
systemctl enable --now docker

install -d -o root -g root -m 0755 /etc/docker
if [[ ! -e /etc/docker/daemon.json ]]; then
  cat > /etc/docker/daemon.json <<'EOF'
{
  "log-driver": "local",
  "log-opts": {
    "max-size": "10m",
    "max-file": "5"
  }
}
EOF
  chmod 0644 /etc/docker/daemon.json
  systemctl restart docker
else
  echo "Preserving existing /etc/docker/daemon.json; verify it configures bounded local/container logs."
fi

install -d -o root -g root -m 0755 /etc/systemd/journald.conf.d
if [[ ! -e /etc/systemd/journald.conf.d/saathi-retention.conf ]]; then
  cat > /etc/systemd/journald.conf.d/saathi-retention.conf <<'EOF'
[Journal]
SystemMaxUse=200M
MaxRetentionSec=14day
EOF
  chmod 0644 /etc/systemd/journald.conf.d/saathi-retention.conf
  systemctl restart systemd-journald
else
  echo "Preserving existing journald retention configuration; verify it is bounded."
fi

if [[ ! -e /etc/apt/apt.conf.d/20auto-upgrades ]]; then
  cat > /etc/apt/apt.conf.d/20auto-upgrades <<'EOF'
APT::Periodic::Update-Package-Lists "1";
APT::Periodic::Unattended-Upgrade "1";
EOF
  chmod 0644 /etc/apt/apt.conf.d/20auto-upgrades
fi

getent group saathi-deploy >/dev/null || groupadd --system saathi-deploy
usermod -aG docker,saathi-deploy "$login_user"

install -d -o root -g saathi-deploy -m 2770 /opt/saathi
install -d -o root -g saathi-deploy -m 2770 /opt/saathi/deploy
install -d -o root -g saathi-deploy -m 0750 /opt/saathi/secrets
install -d -o "$login_user" -g saathi-deploy -m 2770 /opt/saathi/backups
if [[ ! -e /opt/saathi/backups/.backup.lock ]]; then
  install -o root -g saathi-deploy -m 0660 /dev/null /opt/saathi/backups/.backup.lock
elif [[ "$(stat -c '%U:%G:%a' /opt/saathi/backups/.backup.lock)" != "root:saathi-deploy:660" ]]; then
  echo "Refusing to overwrite an existing backup lock with unexpected ownership or mode." >&2
  exit 1
fi
install -d -o root -g root -m 0750 /etc/saathi

install -o root -g saathi-deploy -m 0640 \
  "$repo_root/docker-compose.prod.yml" /opt/saathi/docker-compose.prod.yml
install -o root -g saathi-deploy -m 0640 \
  "$repo_root/.env.prod.example" /opt/saathi/.env.prod.example
for file in Caddyfile deploy.sh rollback.sh backup.sh monitor.sh notify-ops.sh duckdns-update.sh \
            test-backup-restore.sh backup.env.example operations-alert.curl.example \
            duckdns-update.service duckdns-update.timer README.md; do
  install -o root -g saathi-deploy -m 0640 \
    "$repo_root/deploy/$file" "/opt/saathi/deploy/$file"
done
for file in deploy.sh rollback.sh backup.sh monitor.sh notify-ops.sh test-backup-restore.sh duckdns-update.sh; do
  chmod 0750 "/opt/saathi/deploy/$file"
done
install -o root -g root -m 0644 \
  /opt/saathi/deploy/duckdns-update.service /etc/systemd/system/duckdns-update.service
install -o root -g root -m 0644 \
  /opt/saathi/deploy/duckdns-update.timer /etc/systemd/system/duckdns-update.timer

for unit in saathi-backup.service saathi-backup.timer saathi-monitor.service \
            saathi-monitor.timer saathi-notify@.service; do
  target="/etc/systemd/system/$unit"
  if [[ -e "$target" ]] && ! cmp -s "$repo_root/deploy/$unit" "$target"; then
    echo "Refusing to overwrite customized systemd unit $target." >&2
    exit 1
  fi
  install -o root -g root -m 0644 \
    "$repo_root/deploy/$unit" "$target"
done

authorized_keys="$(getent passwd "$login_user" | cut -d: -f6)/.ssh/authorized_keys"
if [[ ! -s "$authorized_keys" ]]; then
  echo "A non-empty authorized_keys file is required before disabling SSH passwords: $authorized_keys" >&2
  exit 1
fi
login_uid="$(id -u "$login_user")"
if [[ "$(stat -c '%u' "$authorized_keys")" != "$login_uid" ]]; then
  echo "The authorized_keys file must be owned by $login_user; refusing SSH hardening." >&2
  exit 1
fi
key_mode="$(stat -c '%a' "$authorized_keys")"
if (( (8#$key_mode & 022) != 0 )); then
  echo "The authorized_keys file must not be group/world writable; refusing SSH hardening." >&2
  exit 1
fi
ssh_hardening="/etc/ssh/sshd_config.d/00-saathi-hardening.conf"
if [[ -e "$ssh_hardening" ]]; then
  echo "Refusing to overwrite existing $ssh_hardening; review it manually." >&2
  exit 1
fi
cat > "$ssh_hardening" <<'EOF'
PermitRootLogin no
PubkeyAuthentication yes
PasswordAuthentication no
KbdInteractiveAuthentication no
EOF
chmod 0644 "$ssh_hardening"
if ! sshd -t; then
  rm -f "$ssh_hardening"
  echo "OpenSSH rejected the hardening configuration; the new file was removed." >&2
  exit 1
fi
effective_ssh="$(sshd -T -C "user=$login_user,host=$(hostname),addr=$ssh_client_ip")"
for required in \
  'permitrootlogin no' \
  'pubkeyauthentication yes' \
  'passwordauthentication no' \
  'kbdinteractiveauthentication no'; do
  if ! grep -Fxq "$required" <<<"$effective_ssh"; then
    rm -f "$ssh_hardening"
    echo "Effective sshd settings do not include '$required'; the new file was removed." >&2
    exit 1
  fi
done
systemctl reload ssh

ufw default deny incoming
ufw default allow outgoing
ufw allow from "$trusted_ssh_cidr" to any port 22 proto tcp comment 'SSH from trusted admin IP'
ufw allow 80/tcp comment 'Caddy HTTP and ACME'
ufw allow 443/tcp comment 'Caddy HTTPS'
ufw --force enable

systemctl daemon-reload
systemctl enable --now saathi-monitor.timer
systemctl enable --now apt-daily.timer apt-daily-upgrade.timer

cat <<EOF
Ubuntu 24.04 ARM64 deployment host is prepared.

Next:
  1. Log out and back in so $login_user receives the docker and saathi-deploy groups.
  2. Verify a new key-based SSH login before closing this session; SSH passwords are now disabled.
  3. Create /opt/saathi/.env.prod from /opt/saathi/.env.prod.example and protect it.
  4. Place the MySQL PKCS12 truststore and its PEM CA file in /opt/saathi/secrets/.
  5. Configure /etc/saathi/duckdns.env before enabling duckdns-update.timer.
  6. Configure OCI backup storage, then enable saathi-backup.timer after a successful manual backup.
  7. Configure /etc/saathi/operations-alert.curl to receive backup, deployment, and host alerts.
  8. Confirm matching OCI NSG rules; UFW does not replace OCI network rules.
EOF
