# Deploying StageFlow (single server, Docker Compose)

> **Status:** the production stack (`docker-compose.prod.yml`) was started and checked locally with `DOMAIN=localhost`
> (Caddy's internal certificate): HTTPS redirect, HSTS, CSP, `Secure` cookies, Swagger closed, no demo data, Prometheus scraping the internal
> port, backup → restore round-trip. It has **not** been deployed to a public server: choosing and paying for a host is your decision.

## 1. Target architecture

```mermaid
flowchart LR
  U[Browser] -- HTTPS 443 --> C[Caddy 2.10<br/>Let's Encrypt, HSTS]
  subgraph server["One VPS (Docker Compose)"]
    C -- web net --> F[Nginx unprivileged 1.30<br/>SPA + /api proxy + CSP]
    F -- web net --> B[Spring Boot 4.2 / Java 25<br/>:8080 API · :9091 Actuator]
    B -- data net (internal) --> M[(MySQL 8.4<br/>volume mysql-data)]
    B -- egress net --> S[(SMTP provider)]
    P[Prometheus 3.8<br/>profile monitoring] -- data net --> B
    G[Grafana 12.4<br/>127.0.0.1:3000] --> P
  end
```
* Only Caddy publishes ports (80, 443). The `data` network is `internal: true`: MySQL and the Actuator port have no route to the internet.
* Containers: non-root (backend uid 10001, Nginx uid 101), `read_only` root filesystem + `tmpfs /tmp`, `cap_drop: ALL`, `no-new-privileges`.
* Logs: Docker `json-file`, 5 × 10 MB per container (retention). Backend logs are structured JSON (ECS) in the `prod` profile.

## 2. Requirements
* A Linux VPS (2 vCPU / 4 GB RAM is comfortable; MySQL + JVM ≈ 1.5 GB idle) with Docker Engine + Compose v2.
* A domain name with an `A`/`AAAA` record pointing to the server; ports 80 and 443 open.
* An SMTP provider for transactional e-mail (host, port 587, username, password) and a sender address on your domain (configure SPF/DKIM at the provider).

## 3. First deployment
```bash
git clone <your repository> /opt/stageflow && cd /opt/stageflow
cp .env.prod.example .env.prod
# fill every value; generate secrets with:
openssl rand -base64 48
chmod 600 .env.prod
docker compose -f docker-compose.prod.yml --env-file .env.prod up -d --build
docker compose -f docker-compose.prod.yml --env-file .env.prod ps
```
The backend runs with `SPRING_PROFILES_ACTIVE=prod`. **It refuses to start** (`ProductionGuard`) if: the JWT secret is the dev default or < 48 characters,
cookies are not Secure, `DEMO_MODE` is on, or `APP_BASE_URL` is not `https://…`. Flyway applies the migrations automatically at start-up (V1 → V8).

For the first administrator, use the operator-only bootstrap described in [PUBLIC_LAUNCH.md](PUBLIC_LAUNCH.md). The earlier manual SQL promotion is superseded.

## 4. Configuration reference
| Variable | Required in prod | Meaning |
|---|---|---|
| `DOMAIN`, `ACME_EMAIL` | ✔ | public host name; Let's Encrypt account e-mail |
| `JWT_SECRET` | ✔ | ≥ 48 random characters (HS256 signing key) |
| `DB_USERNAME`, `DB_PASSWORD`, `MYSQL_ROOT_PASSWORD` | ✔ | MySQL credentials |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_SMTP_AUTH`, `MAIL_STARTTLS`, `MAIL_FROM` | ✔ | SMTP |
| `APP_BASE_URL`, `ALLOWED_ORIGINS` | set by compose from `DOMAIN` | links in e-mails; CORS |
| `MATCHING_MODE` | optional | `hybrid` (default) or `rules` (Smart Match v1 only) |
| `SWAGGER_PUBLIC` | forced `false` by the prod profile | Swagger UI requires an admin |
| `GRAFANA_ADMIN_PASSWORD` | with `--profile monitoring` | Grafana admin |
| `BACKUP_DIR`, `BACKUP_RETENTION_DAYS` | optional | `scripts/backup.sh` |

Secrets live only in `.env.prod` on the server (git-ignored, mode 600). Never commit it; rotate `JWT_SECRET` → every session is invalidated (users log in again).

## 5. Updates and rollback
```bash
cd /opt/stageflow
./scripts/backup.sh                                   # ALWAYS before an update (schema migrations are forward-only)
git fetch && git checkout v1.1.0                      # the version you want
APP_VERSION=1.1.0 docker compose -f docker-compose.prod.yml --env-file .env.prod up -d --build
docker compose -f docker-compose.prod.yml --env-file .env.prod logs -f backend
```
**Rollback:** images are tagged `stageflow-backend:${APP_VERSION}`. If the new version did not run a migration, start the previous tag again
(`APP_VERSION=<previous> … up -d`). If it ran a migration (Flyway V-number increased), the safe path is: restore the backup taken just before
(`scripts/restore.sh`), then start the previous version. (Flyway ignores "future" migrations by default and V3–V6 only add tables/columns, so an older
backend would probably start on the newer schema, but it would ignore the new data — e.g. verification state, outbox — which is why restoring is preferred.)
Migrations V3–V6 are additive (no column dropped), verified by upgrading a real 1.0.0 database: all rows kept, existing users not locked out.

## 6. Backups and restore
```bash
./scripts/backup.sh       # mysqldump --single-transaction (no downtime) + uploads archive, gzip check, retention 14 days
# cron, every night at 02:15:
15 2 * * * cd /opt/stageflow && ./scripts/backup.sh >> backups/backup.log 2>&1
./scripts/restore.sh backups/stageflow-db-<stamp>.sql.gz [backups/stageflow-uploads-<stamp>.tar.gz]
```
Windows (PowerShell 7, Docker Desktop) equivalents: `scripts\backup.ps1`, `scripts\restore.ps1`.
Verified: backup → delete a row → restore → row back, Flyway validates 6 migrations, backend healthy. The **uploads restore** branch of `restore.sh`
was not executed in the development container (its file-removal step was blocked by a safety check): test it once on your server.
Copy backups **off the server** (another machine or object storage) and test a restore regularly: an untested backup is not a backup.

## 7. Monitoring
* Liveness/readiness: Docker healthchecks (backend `/actuator/health/readiness` on 9091 via bash `/dev/tcp`, Nginx `/healthz`, MySQL `mysqladmin ping`).
* External uptime check: point any uptime monitor at `https://<domain>/` and `https://<domain>/api/v1/meta`.
* Metrics: `--profile monitoring` starts Prometheus (15 days retention) and Grafana on `127.0.0.1:3000` only. Reach it with an SSH tunnel:
  `ssh -L 3000:localhost:3000 you@server`, then http://localhost:3000. Useful series: `http_server_requests_seconds_*`, `jvm_memory_used_bytes`,
  `hikaricp_connections_active`, `jdbc_connections_*`. Why optional: on a single small server, Docker healthchecks + an uptime monitor + logs are often enough;
  enable Prometheus/Grafana when you need trends or alerting.
* Logs: `docker compose … logs -f backend` (JSON lines; search with `jq`).

## 8. Security checklist before going public
- [ ] `.env.prod` filled with fresh random secrets, mode 600, not in git
- [ ] DNS points to the server; HTTPS works; `http://` redirects to `https://`
- [ ] SMTP: SPF/DKIM configured; a verification e-mail arrives
- [ ] First admin created, then `/admin` works
- [ ] `./scripts/backup.sh` runs from cron; one restore tested
- [ ] Firewall: only 22, 80, 443 open (e.g. `ufw allow OpenSSH && ufw allow 80,443/tcp && ufw enable`)
- [ ] OS security updates enabled (`unattended-upgrades`)
- [ ] Privacy page and terms reviewed for your context (personal data of students)

## 9. Known limits of this deployment model
* Single backend instance: SSE events and the e-mail dispatcher are not designed for several instances yet (see ADR-016 and ADR-018).
* Uploaded CVs are on a Docker volume on the same disk as the database: include them in off-site backups.
* No CDN; Caddy compresses (zstd/gzip) and Nginx sets long cache headers on hashed assets.
