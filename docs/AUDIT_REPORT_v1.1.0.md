# StageFlow 1.1.0 — Final audit report

_Date: 27 Nov 2026. Starting point: the v1.0.0 ZIP (tag `v1.0.0`). Every "Verified" row below was checked by a real execution in the development
container (tests, browser runs, Docker runs); nothing is marked verified on the basis of reading code alone._

**Legend** — ✅ **Implemented & verified** · 🟡 **Implemented, not (fully) verified** · ⬜ **Not implemented**

## 1. Summary

| Area | Status | Evidence |
|---|---|---|
| P0 — session bug, refresh-token concurrency, IDOR, brute force | ✅ | regression + concurrency + access-control tests |
| P1 — e-mail verification, password reset, frontend refactor & strict typing | ✅ | integration + E2E (real e-mails in Mailpit) |
| P2 — teams, SSE real time, e-mail notifications, accessibility, i18n | ✅ (🟡 admin area English) | integration + E2E + axe |
| P3 — Docker, CI, deployment preparation, docs | ✅ locally / 🟡 CI not run on GitHub, no public deployment | Docker dev & prod stacks run, backup/restore round-trip |
| P4 — Smart Match 2.0 | ✅ implemented & tested / 🟡 no evaluation on real outcomes (no real data) | unit + integration + E2E |
| Tests | ✅ backend 95 · frontend 35 · E2E 28 — all passing | `mvn verify`, `ng test`, `playwright test` |

## 2. Detailed table

| Feature | Initial state (1.0.0) | Problem | Change | Main files | Tests | Actual result | Limits | Status |
|---|---|---|---|---|---|---|---|---|
| Session expiry redirect | `refresh()` cleared the user, then `sessionExpired()` checked the user | expired users stayed on a dead page | refresh never clears; `handleSessionLost()` redirects only on protected pages with `expired=1&returnUrl`; also when the session dies at start-up | `fe/core/auth/auth.store.ts`, `auth.interceptor.ts`, `role.guard.ts`, `session-policy.ts` | `auth.interceptor.spec.ts` (7, incl. REGRESSION), `role.guard.spec.ts`, E2E `session-and-access` | redirect + return to the requested page in Chromium | — | ✅ |
| Refresh-token concurrency | rotation without lock | parallel tabs → false reuse → logout (worse under REPEATABLE READ) | `FOR UPDATE`, conditional claim, 10 s grace, family revocation + audit, `revoke_reason` | `be/auth/AuthService.java`, `RefreshTokenRepository.java`, V3 | `RefreshTokenConcurrencyIntegrationTest` (8 threads) | no false logout; replay revokes the family | replay within 10 s not detected | ✅ |
| Brute-force protection | in-memory map | lost on restart, per instance | MySQL `login_throttle` (hashed keys, atomic upsert), 5/IP+email, 20/email per 15 min | `be/security/LoginAttemptService.java`, V3 | `LoginAttemptServiceTest`, `AuthFlowIntegrationTest` | blocks after limits | no CAPTCHA | ✅ |
| IDOR on non-public offers | detail/favorite/match/report reachable by id | data leak of drafts | `isPubliclyVisible()` everywhere | `be/internship/*`, `be/favorite/*`, `be/matching/*`, `be/admin/*` | `AccessControlIntegrationTest` (6) | 404 for drafts/archived | — | ✅ |
| E-mail verification | none | fake e-mails, no ownership proof | unverified accounts can't log in (403 only after a correct password), 24 h single-use hashed links, resend (60 s / 5 h⁻¹), existing users back-filled as verified | `be/auth/*`, `fe/features/auth/account-pages.ts`, V3 | `AuthFlowIntegrationTest`, E2E `account.spec.ts` | full flow with a real e-mail in Mailpit | — | ✅ |
| Forgot / reset password | none | locked-out users | 30 min single-use link, generic answers, all sessions revoked | same | same | verified in browser + tests | — | ✅ |
| Transactional e-mail | none | — | outbox in the business transaction, dispatcher with retries 1/5/30/120 min, dedup, masked logs, HTML-escaped templates | `be/mail/*`, V4 | `EmailDispatcherTest` (6), `EmailTemplatesTest`, `NotificationIntegrationTest` | e-mails delivered to Mailpit through the Docker stack | single instance (no `SKIP LOCKED`) | ✅ |
| E-mail preferences, reminders, digest | none | — | per-category preferences, interview reminder 24 h before, opt-in weekly digest (dedup per ISO week) | `be/mail/NotificationPreference*`, `be/interview/InterviewReminderJob.java`, `be/matching/WeeklyDigestJob.java`, `fe/features/settings/*` | `SmartMatchIntegrationTest` (digest ×2 = 1), `NotificationIntegrationTest` | preferences saved optimistically in UI | reminder job not exercised by a time-travel test | ✅ (🟡 reminder) |
| Recruiting teams | several recruiters possible in DB, no UI | — | invite / accept (new or existing user) / roles / revoke / remove (sessions revoked) / last-owner rule / audit | `be/company/InvitationService.java`, `TeamController.java`, `fe/features/recruiter/team/*`, `fe/features/auth/invitation-accept.component.ts`, V5 | `TeamIntegrationTest` (4), E2E invitation by e-mail | invited colleague registers from the e-mail and sees the company's offers | — | ✅ |
| Real-time notifications/messages | 30 s polling | latency | SSE after commit (max 5 streams/user, 25 s ping), EventSource client with backoff, 60 s polling fallback, live indicator; Nginx no buffering; Caddy `flush_interval -1` | `be/realtime/*`, `fe/core/realtime/realtime.service.ts`, `frontend/nginx.conf`, `deploy/Caddyfile` | E2E `realtime-team.spec.ts` (dev server and Docker/Nginx) | student badge updates without reload | single instance; not tested through Caddy | ✅ |
| Frontend structure & typing | admin pages in one file, inline templates, non-strict | maintainability | strict/strictTemplates/strictStandalone, 29 components split, admin split per page, `loadState` + error state with retry, takeUntilDestroyed | `fe/**` | build + 35 Vitest | 0 type errors | — | ✅ |
| CSRF cookie loss | — (found in E2E) | 403 on refresh/login | `csrfInterceptor` re-primes the cookie | `fe/core/auth/csrf.interceptor.ts` | `csrf.interceptor.spec.ts` | fixed | — | ✅ |
| NgRx decision | signals | — | re-evaluated, still not needed (ADR-024) | `docs/DECISIONS.md` | — | — | — | ✅ |
| Accessibility WCAG 2.2 AA | not audited | contrast, link style, target size, names | token contrast, underlined links, 24 px targets, aria fixes, focus trap, keyboard "Move to…" alternative to drag & drop | `frontend/src/styles.scss`, `fe/features/recruiter/pipeline.*`, `fe/shared/command-palette.component.ts` | E2E `a11y-responsive.spec.ts` (axe on 13 pages, light/dark) | 0 serious/critical violations | axe ≠ full audit; no screen-reader session | ✅ (🟡 manual SR) |
| i18n EN/FR/AR + RTL | English only | — | typed dictionaries (compile-time completeness), language selector + persistence, `<html lang dir>`, LOCALE_ID, logical CSS | `fe/i18n/*`, layouts, pages | `i18n.spec.ts`, E2E RTL | AR renders RTL; server English text isolated | admin area + server explanations in English | ✅ (🟡 admin) |
| Mobile header overflow | — (found in E2E) | horizontal scroll at 375 px | language selector moved to the mobile menu | `fe/layouts/public-layout.*` | E2E responsive | no horizontal scroll | — | ✅ |
| Smart Match 2.0 | rules only | no use of CV text | PDFBox extraction + backfill, 124 synonyms, TF-IDF, percentile, hybrid 80/20, explanations, sensitive/platform word filtering, recruiters keep rules-v1, `MATCHING_MODE` switch, evaluation endpoint | `be/matching/**`, `be/student/ResumeText*`, V6, `fe/shared/match-panel.*`, `fe/features/admin/admin-dashboard/matching-evaluation.component.ts` | 22 unit + `SmartMatchIntegrationTest` (3) + E2E `smart-match.spec.ts` (3) | works on demo data and on an upgraded 1.0 database | lexical model, no OCR, no real-outcome evaluation | ✅ (🟡 evaluation) |
| Admin statistics | entity loading | N+1 / memory | aggregate queries | `be/analytics/AnalyticsService.java`, repositories | E2E admin | same numbers | — | ✅ |
| Production profile | defaults usable in prod | insecure deploy possible | `prod` profile + `ProductionGuard` (secret, Secure cookies, demo, https base URL), Swagger closed, JSON logs | `be/config/ProductionGuard.java`, `application-prod.yml` | `ProductionGuardTest` (6) + prod stack run | refuses bad config | — | ✅ |
| Actuator / metrics | on the public port | exposure | management port 9091 with its own chain, Prometheus registry | `be/security/SecurityConfig.java`, `application.yml` | prod stack: Prometheus target `up`; public `/actuator` → SPA/401 | ✅ | — | ✅ |
| Docker images | root Nginx, curl in backend, healthcheck on public port | attack surface, broken healthcheck after the port move | non-root (10001 / 101), no curl (bash `/dev/tcp`), nginx-unprivileged 1.30, CSP, SSE location, `/healthz` | `backend/Dockerfile`, `frontend/Dockerfile`, `frontend/nginx.conf`, `frontend/security-headers.conf` | dev stack + E2E against it | all containers healthy | sandbox builds need a CA-injected temporary copy | ✅ |
| Compose dev / prod | one compose, no mail | — | dev: + Mailpit, localhost-bound ports; prod: Caddy HTTPS, internal data network, read-only, cap_drop, log rotation, optional Prometheus/Grafana | `docker-compose.yml`, `docker-compose.prod.yml`, `deploy/*`, `.env*.example` | prod run with `DOMAIN=localhost` | HTTPS/HSTS/CSP/Secure cookies/no demo/only 80-443 | real Let's Encrypt not exercised (localhost uses Caddy's internal CA) | ✅ (🟡 public TLS) |
| Backups | none | data loss | `backup.sh/.ps1` (single-transaction dump + uploads, gzip check, retention), `restore.sh/.ps1` | `scripts/*` | round-trip on the prod stack | DB restored, Flyway OK | uploads-restore branch not executed; PowerShell scripts not run (no Windows here) | 🟡 |
| CI | build + tests | no coverage, no E2E, no scans | JaCoCo, frontend coverage, E2E on Docker stack, npm audit, Trivy (SHA-pinned), CodeQL, artifacts | `.github/workflows/ci.yml`, `codeql.yml` | YAML validated; each step run locally in an equivalent way | — | **not run on GitHub**; Trivy not runnable in the sandbox | 🟡 |
| Database | V1–V2 | — | V3–V6 additive; EXPLAIN of hot queries | `db/migration/V3…V6`, `docs/database/DATABASE_SCHEMA.md` | Testcontainers every run + upgrade test from a real 1.0.0 DB | row counts identical after upgrade | EXPLAIN on small data | ✅ |
| Documentation | README, architecture, UML, guide | outdated after 1.1 | README, ARCHITECTURE, SECURITY, DATABASE, API (94 endpoints, generated), DEPLOYMENT, TESTING, CHANGELOG, PROJECT_STATUS, BACKLOG, DECISIONS (27 ADRs), SMART_MATCH, LEARNING_GUIDE (+1.1 lessons), LEARNING_GUIDE_CONCEPTS (28×14 + request flow + matrix), UML (21 Mermaid diagrams) | `docs/**`, root `*.md` | 20/21 Mermaid blocks parse; every file path cited in the concepts guide exists | — | — | ✅ |
| GitHub repository | not created | push blocked (no GitHub connection) | — | — | — | — | needs your GitHub connection + `owner/repo` | ⬜ |
| Public deployment | — | needs a host & domain (paid) | not done on purpose (your authorization required) | — | — | — | — | ⬜ |
| MFA, load tests, multi-instance SSE/outbox, OCR, neural embeddings | — | — | documented as next steps | `ROADMAP.md` | — | — | — | ⬜ |

## 3. Test results (27 Nov 2026)

| Suite | Command | Result |
|---|---|---|
| Backend unit + integration | `cd backend && mvn verify` | **95 passed**, 0 failed (64 unit, 31 integration, MySQL 8.4 Testcontainers) |
| Backend coverage (JaCoCo, lines) | same | see §4 |
| Frontend unit | `cd frontend && npx ng test --watch=false --coverage` | **35 passed**, 0 failed — 77 % lines of loaded files |
| E2E | `cd e2e && npx playwright test` | **28 passed** against `ng serve` (2.9 min, fresh DB) and **28 passed** against the rebuilt Docker stack started with `docker compose up --wait` (`E2E_BASE_URL=http://localhost:8081`, 1.4 min) |
| CI smoke checks | same `curl` commands as the CI job | public API 200, CSP header present, `/api/v1/stream` anonymous → 401 |
| Production build | `npx ng build --configuration production` | OK — initial 536.5 KB raw / 135.6 KB transferred, 61 JS files (lazy pages) |
| Flyway | fresh DB and upgrade from 1.0.0 | V1→V6 OK; upgrade V3→V6 OK, data intact |

## 4. Coverage (JaCoCo lines, critical logic)
| Package | Lines | Branches | Critical? |
|---|---|---|---|
| `application` | 92.1 % | 71.2 % | yes |
| `auth` | 93.5 % | 69.6 % | yes |
| `company` | 68.3 % | 40.7 % | yes |
| `config` | 100.0 % | 81.8 % | yes |
| `mail` | 96.8 % | 87.8 % | yes |
| `matching` | 95.9 % | 78.5 % | yes |
| `matching.text` | 98.4 % | 88.2 % | yes |
| `notification` | 77.8 % | 54.5 % | yes |
| `realtime` | 69.5 % | 35.7 % | yes |
| `security` | 91.9 % | 73.3 % | yes |
| `(root)` | 33.3 % | 100.0 % |  |
| `admin` | 24.5 % | 10.0 % |  |
| `analytics` | 15.9 % | 0.0 % |  |
| `catalog` | 75.9 % | 50.0 % |  |
| `demo` | 7.4 % | 27.3 % |  |
| `favorite` | 32.0 % | 16.7 % |  |
| `internship` | 70.2 % | 40.6 % |  |
| `interview` | 60.1 % | 28.6 % |  |
| `messaging` | 87.5 % | 52.9 % |  |
| `shared.exception` | 59.3 % | 33.3 % |  |
| `shared.util` | 100.0 % | 50.0 % |  |
| `shared.web` | 100.0 % | 100.0 % |  |
| `student` | 67.4 % | 34.4 % |  |
| `user` | 72.7 % | 100.0 % |  |
| **total** | **68.4 %** | **57.6 %** | |

Critical logic above 80 % of lines: `auth`, `security`, `application`, `mail`, `matching`, `matching.text`, `config`. Below 80 %: `company` (68 %:
company profile editing paths), `realtime` (70 %: SSE paths are exercised by E2E, which JaCoCo does not instrument — it only measures the Maven test run)
and `notification` (78 %). Low packages (`admin`, `analytics`, `demo`, `favorite`) are listing/statistics endpoints and the demo seeder,
exercised by E2E rather than unit tests. The objective "> 80 % on critical logic" is therefore **met for 7 of 10 critical packages, not for all**.

## 5. Regression, roles and console checks
* Roles: student/recruiter/admin route guards (`role.guard.spec.ts`), API role rules and ownership (`AccessControlIntegrationTest`, `RecruitmentPipelineIntegrationTest`, `TeamIntegrationTest`,
  `SmartMatchIntegrationTest` admin-only evaluation).
* Console: `console-errors.spec.ts` (no JS error / CSP violation on 8 pages) passes against ng serve and against Nginx with the strict CSP.
* v1.0 journeys still pass (`stageflow.spec.ts`: search, apply, Kanban drag & drop with rollback, interview, messaging, notifications, moderation, palette).
* Dependencies: `npm audit --omit=dev` → 0 vulnerabilities (frontend, e2e). Maven dependencies not scanned locally (Trivy blocked) → CI.

## 6. Screenshots (new in 1.1.0)
Captured from the running 1.1.0 stack (Chromium, deviceScaleFactor 2): `16-smart-match-2-hybrid.png`, `17-smart-match-2-panel.png`, `18-student-dashboard-ar-rtl.png`,
`19-settings-fr-dark.png`, `20-recruiter-team.png`, `21-admin-matching-evaluation.png`, `22-check-email.png`, `23-mobile-landing-ar.png` (in `docs/screenshots/`).

## 7. What you must do yourself
1. Connect GitHub and give me `owner/repo` → I push; then read the first CI / CodeQL / Trivy results.
2. Choose a host and domain if you want a public deployment (then follow `docs/DEPLOYMENT.md`).
3. On Windows, run `scripts\backup.ps1` once against your Docker Desktop stack (not executable in this Linux container).
