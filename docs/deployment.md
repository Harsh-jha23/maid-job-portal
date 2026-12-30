# Docker Development and Production Deployment

## Services and network flow

### Local development (`docker-compose.yml`)

```text
Browser ── HTTP localhost:8080 ──> Caddy
                                   ├── static files from /srv
                                   └── proxy network ──> backend:8080
                                                         └── database network
                                                             └── mysql:3306
```

- **Caddy** is the only service with a published port. It binds to `127.0.0.1` on the host, serves the static frontend, proxies API requests without stripping their path or query string, and mounts persistent `/data` and `/config` volumes.
- **Spring Boot** runs with the `dev` profile on both Compose-only `proxy` and `database` bridge networks. Its 8080 port is not published to Windows/the Internet. The profile intentionally exposes development OTPs and must remain local.
- **MySQL 8.4** runs locally only on the `database` network, with no published database port. Caddy is not attached to this network. Its data is in the named `mysql-data` volume. Backend startup waits for MySQL's health check.
- **Evidence files** use the persistent `evidence-data` volume.
- Caddy waits for the backend health check. Container memory, reservation, and CPU limits have conservative defaults and can be changed through `.env`.

### Production (`docker-compose.prod.yml`)

```text
Internet ── HTTP/HTTPS :80/:443 ──> Caddy ── /api/* ──> Spring Boot
                                                         │
                                                         └── TLS/3306 ──>
                                                             OCI HeatWave
                                                             private endpoint
```

- The production file defines **only Caddy and Spring Boot**; it does not define or start a MySQL container.
- Caddy publishes ports 80 and 443, obtains/renews HTTPS certificates for `DOMAIN`, redirects HTTP to HTTPS, and retains certificate state in `caddy-data` and `caddy-config`.
- Spring Boot has no host-published port. It connects to the configured Oracle MySQL HeatWave private-endpoint hostname on port 3306 using Connector/J `sslMode=VERIFY_IDENTITY` and a mounted PKCS12/JKS truststore.
- Both services use a private-to-the-Compose-project bridge network. Spring Boot's egress must be routable from the OCI VM to the database private endpoint. The VM's VCN security lists/NSGs must allow the app VM to reach that endpoint; the database must not be made publicly accessible for this deployment.
- The production defaults assume a small VM (about 4 GiB RAM / 2 OCPUs): Spring Boot is capped at 1.5 GiB and 1.5 CPUs; Caddy is capped at 256 MiB and 0.5 CPU. Tune these limits to observed load and VM capacity. MySQL is managed by OCI and consumes no VM container resources.

## Windows: local development

Run from the repository root in PowerShell. Install/start Docker Desktop first.

```powershell
Copy-Item .env.example .env
notepad .env
```

Set unique values for `DB_PASSWORD`, `MYSQL_ROOT_PASSWORD`, and `OTP_PEPPER` (at least 32 bytes). Leave admin bootstrap disabled unless you explicitly need a local admin; if enabled, set a unique phone and password. `.env` is ignored by Git.

Start and inspect the local stack:

```powershell
docker compose -f docker-compose.yml config --quiet
docker compose -f docker-compose.yml up --build -d
docker compose -f docker-compose.yml ps
docker compose -f docker-compose.yml logs -f backend
```

Expected URLs:

```text
http://localhost:8080/
http://localhost:8080/worker-register.html
http://localhost:8080/api/v1/health
```

If another local process already owns port 8080, use a temporary override:

```powershell
$env:LOCAL_HTTP_PORT = "8082"
docker compose -f docker-compose.yml up --build -d
```

Then use `http://localhost:8082`. The Compose default remains `localhost:8080`.

### Local smoke checks

```powershell
$port = if ($env:LOCAL_HTTP_PORT) { $env:LOCAL_HTTP_PORT } else { "8080" }
$baseUrl = "http://localhost:$port"

# Static frontend and API path/query proxy
(Invoke-WebRequest -UseBasicParsing "$baseUrl/worker-register.html").StatusCode
(Invoke-WebRequest -UseBasicParsing "$baseUrl/assets/js/app.js").StatusCode
Invoke-RestMethod "$baseUrl/api/v1/health"
Invoke-RestMethod "$baseUrl/api/v1/jobs?page=0&size=1"

# A session-backed CSRF token request should issue a JSESSIONID cookie.
$csrf = Invoke-RestMethod `
  -Uri "$baseUrl/api/v1/auth/csrf" `
  -SessionVariable saathiSession
$csrf.headerName
$saathiSession.Cookies.GetCookies([uri]$baseUrl) |
  Select-Object Name, HttpOnly, Secure, Path

# A state-changing request without a CSRF header should be rejected (403).
try {
  Invoke-WebRequest -UseBasicParsing `
    -Uri "$baseUrl/api/v1/auth/otp-challenges" `
    -Method Post `
    -ContentType "application/json" `
    -Body "{}"
} catch {
  [int]$_.Exception.Response.StatusCode
}

# With the token, the same deliberately incomplete request passes CSRF and
# reaches request validation (400 rather than 403); it does not create an OTP.
try {
  Invoke-WebRequest -UseBasicParsing `
    -Uri "$baseUrl/api/v1/auth/otp-challenges" `
    -Method Post `
    -WebSession $saathiSession `
    -Headers @{ "X-CSRF-TOKEN" = $csrf.token } `
    -ContentType "application/json" `
    -Body "{}"
} catch {
  [int]$_.Exception.Response.StatusCode
}

# Verify restart and readiness without removing persistent volumes.
docker compose -f docker-compose.yml restart backend
docker compose -f docker-compose.yml ps
Invoke-RestMethod "$baseUrl/api/v1/health"
docker compose -f docker-compose.yml restart caddy
(Invoke-WebRequest -UseBasicParsing $baseUrl).StatusCode
```

`JSESSIONID` is HTTP-only and SameSite=Lax. The local profile intentionally sets `Secure=false` because the local origin is HTTP. Production uses HTTPS and Secure cookies. Backend integration tests also cover CSRF acceptance/denial, session rotation, and logout invalidation.

To stop containers but retain the database, evidence, and Caddy volumes:

```powershell
docker compose -f docker-compose.yml stop
```

Do not use `down -v` on a stack containing data you need.

## OCI Always Free production deployment

The current target is Ubuntu ARM64 on `VM.Standard.A1.Flex`, with MySQL HeatWave
Always Free in the home region, private database networking, DuckDNS or a custom
domain, Caddy automatic HTTPS, and a manually approved GitHub Actions
deployment. Production images are scanned and deployed by immutable registry
digest, not by a mutable tag or Git SHA. Follow the account, Console, network,
database, DNS, VM, credential, CI/CD, backup, rollback, and acceptance
instructions in [`deploy/README.md`](../deploy/README.md) and
[`deployment-guide.md`](deployment-guide.md). No infrastructure is provisioned
by CI.

## Spring profiles

- **`dev`**: local MySQL, development OTP responses, and development OpenAPI. Used only by the loopback-bound local Compose stack.
- **`test`**: test-specific OTP behavior and clean MySQL/Testcontainers configuration. Run the backend suite from `backend/` with `mvn test` where Maven/Docker are available.
- **`prod`**: Oracle MySQL HeatWave external endpoint, required SMS and OTP secrets, Secure session cookies, API docs disabled, and mandatory TLS certificate plus hostname verification for the database.

The implicit Spring profile is `prod`; set a profile explicitly for local/test runs. No production credentials belong in the repository or image.
