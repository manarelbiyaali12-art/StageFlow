> **Current branch: StageFlow Launch Candidate.** The historical checkpoint results below are preserved for traceability. See FINAL_AUDIT_REPORT.md for the latest changes and actual checks. A full integrated build, privileged MFA, independent security review and public launch are not completed.

# PROJECT_STATUS — StageFlow

_Last update: 27 Nov 2026 — version **1.1.0** ("Production Ready & Engineering Excellence"). Full table: [docs/AUDIT_REPORT_v1.1.0.md](docs/AUDIT_REPORT_v1.1.0.md)._

## Where we are
- **Reference implementation 1.1.0:** all priorities P0 → P4 of the 1.1 brief are implemented; see the audit report for what is verified and what is not.
- **Learning track:** [docs/LEARNING_GUIDE.md](docs/LEARNING_GUIDE.md) (lessons, incl. 1.1-A → 1.1-H) and [docs/LEARNING_GUIDE_CONCEPTS.md](docs/LEARNING_GUIDE_CONCEPTS.md)
  (28 concepts × 14 points, request flow line by line, skills matrix). Your progress goes in [LEARNING_LOG.md](LEARNING_LOG.md).

## Technologies & versions (checked against Maven Central, npm and Docker Hub, 27 Nov 2026)
Java 25 LTS · Spring Boot 4.2.0 · springdoc-openapi 3.2.1 · PDFBox 3.0.8 · JaCoCo 0.8.16 · MySQL 8.4 LTS · Angular 22.3 · TypeScript 6.0 · Node 24 LTS ·
Vitest 5.1 (+ @vitest/coverage-v8 5.1.2) · Playwright 1.63 + @axe-core/playwright 4.14.1 · Mailpit v1.34 · nginx-unprivileged 1.30 · Caddy 2.10 ·
Prometheus v3.8.0 · Grafana 12.4.0 · GitHub Actions: checkout v7, setup-java v6, setup-node v7, upload-artifact v7, codeql-action v4, trivy-action v0.36.0 (pinned by SHA).

## What was verified, and how (real executions, 27 Nov 2026)
| Check | Result |
|---|---|
| `mvn verify` (backend) | **95 tests passed** (64 unit, 31 integration on MySQL 8.4 / Testcontainers) — JaCoCo report generated |
| Coverage (lines) | auth 93.5 % · security 91.9 % · application 92.1 % · mail 96.8 % · matching 95.9 % · matching.text 98.4 % · config 100 % · below 80 %: company 68 %, realtime 70 %, notification 78 % · whole backend 68.4 % |
| `ng test --coverage` (frontend) | **35 tests passed**; 77 % of lines in the files loaded by the tests (not whole-app coverage) |
| Playwright E2E | **28 tests** — full suite run against `ng serve` and against the **Docker stack** (Nginx + CSP + SSE proxy) |
| Accessibility | axe (WCAG 2.0/2.1/2.2 A+AA rules): 0 serious/critical violations on 13 pages, light and dark |
| Flyway | V1 → V6 on an empty database **and** upgrade of a real 1.0.0 database (row counts unchanged, users not locked out) |
| `ng build` production | OK, strict templates; initial bundle **536.5 KB raw / 135.6 KB transferred** (was 454 KB in 1.0: three dictionaries + fr/ar locale data) |
| Docker dev stack | images build; MySQL, Mailpit, backend, frontend healthy; e-mail verification flow through Nginx |
| Docker prod stack (`DOMAIN=localhost`) | HTTPS redirect, HSTS, CSP, Secure cookies, Swagger 401, no demo data, Prometheus target up, only 80/443 published |
| Backup / restore | backup → delete → restore → data back; uploads archive contains the files (uploads-restore branch not executed, see DEPLOYMENT.md) |
| Mermaid diagrams | 21/21 parse with mermaid 11.12.1 |

> Docker builds in the development sandbox use the sandbox TLS certificate injected into a *temporary copy* of the build context (never committed).
> **GitHub Actions has not run yet** (the repository is not pushed); **Trivy** could not run in the sandbox (registry blocked by the network policy).

## Not done / not verified (honest list)
- No public deployment (needs your choice of host and domain); prod stack verified locally only.
- CI workflows not executed on GitHub; CodeQL and Trivy results unknown.
- SSE and the e-mail dispatcher are single-instance designs (documented in ADR-016 / ADR-018).
- Smart Match 2.0 not evaluated on real outcomes (no real data); no OCR for scanned CVs; no Arabic skill aliases.
- Admin pages and server-generated explanations are English-only (the UI says so in FR/AR).
- No MFA, no load tests, no screen-reader session (axe only), browsers other than Chromium not tested.
- Translation dictionaries are in the initial bundle (lazy-loading them is a possible optimisation).

## Architecture decisions
[docs/DECISIONS.md](docs/DECISIONS.md) — 27 ADRs (15 → 27 new in 1.1: refresh concurrency, SSE, DB throttle, outbox, single-use tokens, teams, management port,
production guard, runtime i18n, still no NgRx, local Smart Match, honest evaluation, strict CSP).

## Errors met in 1.1 and their fixes (selection)
| Error | Cause | Fix |
|---|---|---|
| Verification/reset "succeeded" but nothing saved | `@Modifying(clearAutomatically)` detached the user entity | reload the user after `markUsed` (caught by `AuthFlowIntegrationTest`) |
| False "token reuse" with parallel refreshes | MVCC snapshot hid the winner's update | `SELECT … FOR UPDATE` + 10 s grace |
| 403 on refresh/login after cookies were cleared | XSRF cookie missing | `csrfInterceptor` re-primes it |
| Session-expired redirect missing `expired=1` | session died while the app was booting | `init()` marks `sessionExpired` when the silent refresh fails |
| E2E SSE test hung 60 s | `textContent()` waited for a badge that is only rendered when count > 0 | read the badge count without waiting |
| Backend container never healthy | healthcheck called the public port, Actuator moved to 9091 | healthcheck on 9091 via bash `/dev/tcp` (no curl) |
| Backup script crashed on `MAIL_FROM=StageFlow <…>` | the env file was `source`d by bash | read only the needed keys |
| Every demo CV "similar" to every demo offer | shared "fictional demo" labels | platform words removed before TF-IDF |
| Arabic page showed "of 4 listed skills matched 2" | English server text inside RTL | `lang="en" dir="ltr"` / `dir="auto"` isolation |

## Next step
Push to GitHub (connect GitHub, then give me `owner/repo`), watch the first CI run, then choose a host and follow [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md).
