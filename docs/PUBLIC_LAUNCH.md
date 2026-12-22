# Public launch runbook — StageFlow Launch Candidate

This package is source code and supporting media, not a hosted service. The new branch has not passed an integrated build here. Do not expose personal data or advertise it as a production release before the gates below pass.

## 1. Validate first
On Windows with Docker Desktop running, Java 25, Maven, Node 24 and network access, extract the ZIP, open PowerShell in `stageflow` and run `powershell -ExecutionPolicy Bypass -File .\verify-local.ps1`. Stop other dev instances to avoid port collisions. This creates its own randomly named test project; its cleanup deletes only that project's temporary data. For a local demo, use `start-local.ps1` instead. Open `http://localhost:8081`. The demo credentials in README are for fictional local data only. Never publish a demo environment.

Run the security and accessibility checks in `docs/TESTING.md`. Run the actual GitHub workflow, examine the resulting reports, test a complete backup/restore including uploads, verify mail and rate limits, and commission a security review. Enable MFA for privileged roles before allowing real users. Establish privacy terms, controller contact details, incident response, a file scanning policy and retention rules appropriate for the deployment. Existing documentation is not a legal certification.

## 2. Domain and infrastructure
Choose and register a domain that you own; do not assume any example domain is available or belongs to StageFlow. Use a Linux server with sufficient CPU, RAM, SSD storage, Docker Engine and Compose. Use a staging environment first. Point DNS A/AAAA records to that server only after configuring it. Restrict inbound ports to SSH (trusted IPs) and 80/443. Set up authenticated transactional SMTP and configure SPF/DKIM/DMARC with your provider. Use dedicated production volumes: never restore a fictional demo database into production.

Copy `.env.prod.example` to `.env.prod`, set `DOMAIN`, `ACME_EMAIL`, random JWT/database secrets, SMTP parameters, and `SEO_INDEXING_ENABLED=false` initially. Use `openssl rand -base64 48` for random values; `chmod 600 .env.prod`. Never commit this file. Do not publish `docker compose config` output: it includes secrets. The production profile disables demo seeding and public Swagger. Build and inspect health:

```bash
docker compose -f docker-compose.prod.yml --env-file .env.prod up -d --build --wait
docker compose -f docker-compose.prod.yml --env-file .env.prod ps
```

## 3. First administrator (operator-only)
On the trusted deployment host, run `python3 -m venv .admin-venv` then `.admin-venv/bin/pip install bcrypt` and `.admin-venv/bin/python scripts/create-admin-env.py`. Use an e-mail mailbox you control and a unique strong password. The script creates `.env.admin.bootstrap` with a BCrypt cost-12 hash, not the plaintext password. The bootstrap path is production-only, is enabled explicitly, checks that no admin exists and never elevates an existing account. Use only a single backend instance for bootstrap. If the first admin already exists, the runner does nothing. Verify the account and immediately disable the temporary bootstrap:

```bash
docker compose -f docker-compose.prod.yml --env-file .env.prod --env-file .env.admin.bootstrap up -d --build --wait backend
# After successful sign-in and checking the actual admin role:
rm .env.admin.bootstrap
docker compose -f docker-compose.prod.yml --env-file .env.prod up -d --force-recreate --wait backend
```

The old SQL promotion example is superseded. MFA is still an open release gate. Keep administrator access tightly controlled and never use a demo password.

## 4. Real offers and Google discovery
Start with genuine company accounts, verify companies, publish legitimate offers and test a new student registration, e-mail verification, search, application, recruiter review and interview. A company creates an offer through the recruiter UI; after publication it becomes discoverable in the live database query. Search does not use the ShopPulse model or static files. Do not import third-party job listings without permission or publish fabricated company data.

Once HTTPS, legal pages, security and smoke tests pass, set `SEO_INDEXING_ENABLED=true` and recreate the backend. The `robots.txt` endpoint will advertise `/sitemap.xml`, which provides a sitemap index and pages of current PUBLISHED offers that have not expired. `robots.txt` blocks crawling when disabled or demo mode is on. It is not a security control and does not guarantee de-indexing previously known URLs. Nginx also sends noindex for private workspace/account routes. Individual offer metadata is populated by Angular; this SPA does not yet provide server-side rendered job detail pages or verified structured job posting data. Add SSR/prerender and verify real crawler rendering before relying on rich job-search results. No public ranking or indexing is guaranteed.

```bash
curl -fsS https://YOUR-DOMAIN/robots.txt
curl -fsS https://YOUR-DOMAIN/sitemap.xml
curl -fsS https://YOUR-DOMAIN/sitemap-pages.xml
```

Verify ownership in Google Search Console, submit the sitemap, inspect URLs and request indexing of key public pages. Public discovery is an external search-engine decision. It may take time and there is no guaranteed ranking for the name StageFlow. Monitor crawl errors and expired offers. Never expose account pages, private CVs or data exports to crawlers. A real product also needs real partner companies, moderation and customer support.

## 5. Operations / scale
Keep the monolith initially, monitor p95 API latency, database query times, request errors, memory, CPU and outbox backlog. The launch changes batch directory counts and cancel stale browser requests. These are architectural improvements, not measured performance results. The database has existing status/deadline and publication indexes; validate with EXPLAIN and realistic data before choosing full-text search, Redis or multiple application instances. Test with at least a representative data volume and increasing concurrent users. Establish measured SLOs and backups; do not claim a capacity figure without measurements.
