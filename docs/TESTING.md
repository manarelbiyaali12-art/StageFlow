# Testing StageFlow

> Every number below was produced by actually running the suites (27 Nov 2026, in the development container). Re-run them yourself: numbers
> on your machine are the ones that count.

## 1. Pyramid

| Level | Tool | Where | Count | What it proves |
|---|---|---|---|---|
| Unit (backend) | JUnit 6, Mockito, AssertJ | `backend/src/test/java/**` (not `it/`) | 64 | business rules, state machines, matching maths, security helpers, e-mail retry/backoff, prod guard |
| Integration (backend) | Spring Boot test, MockMvc, **Testcontainers MySQL 8.4** | `backend/src/test/java/dev/stageflow/it` | 31 | real HTTP → security filters → services → Flyway-migrated MySQL |
| Unit (frontend) | Vitest (Angular `ng test`) | `frontend/src/**/*.spec.ts` | 35 | session/refresh interceptor (regression of the 1.0 bug), guards, CSRF, validators, i18n, async state |
| End-to-end | Playwright 1.63 + axe-core | `e2e/tests` | 28 | full journeys in Chromium against a running stack, accessibility (WCAG 2.2 AA rules), responsive |

## 2. Commands (Windows PowerShell or bash)

```bash
# Backend: unit + integration tests + JaCoCo report (needs Docker running for Testcontainers)
cd backend
mvn verify
# report: backend/target/site/jacoco/index.html
```

```bash
# Frontend: unit tests (+ coverage report in frontend/coverage/)
cd frontend
npx ng test --watch=false --coverage
```

```bash
# E2E: start the stack on a FRESH database with DEMO_MODE=true, then
cd e2e
npm ci
npx playwright install chromium
npx playwright test
# against the Docker stack instead of ng serve:
# PowerShell:  $env:E2E_BASE_URL="http://localhost:8081"; npx playwright test
```

## 3. Backend tests worth reading first
| Test | Scenario |
|---|---|
| `RefreshTokenConcurrencyIntegrationTest` | 8 threads refresh with the same token at once: no false "reuse detected", one family; a real replay later revokes the family |
| `AuthFlowIntegrationTest` | register → login refused until verified → verify link → auto-login; forgot/reset (single use, sessions revoked); no user enumeration |
| `AccessControlIntegrationTest` | IDOR: draft/archived offers invisible, other students' applications 404, other companies' pipelines 404 |
| `TeamIntegrationTest` | invitations (accept as new/existing user), roles, last-owner rule, removal revokes sessions, isolation between companies |
| `RecruitmentPipelineIntegrationTest` | board, private notes never shown to students, "shortlist before interview" rule, https-only meeting links, terminal states |
| `NotificationIntegrationTest` | notification + outbox e-mail + preferences + dedup |
| `SmartMatchIntegrationTest` | PDF text extraction, "k8s" synonym, hybrid score breakdown, recruiters keep rules-v1, recommendations, weekly digest idempotency, admin-only evaluation |
| `EmailDispatcherTest` | SMTP failure → retry 1/5/30/120 min → FAILED; never sends twice; masked addresses in logs |
| `ProductionGuardTest` | prod refuses dev secret, short secret, non-Secure cookies, demo mode, http base URL |

## 4. E2E journeys (Playwright)
`account.spec.ts` (registration → real e-mail in Mailpit → verification, forgot/reset password), `session-and-access.spec.ts` (expired session → login → back to the page;
IDOR checks), `realtime-team.spec.ts` (status change reaches the student over SSE without reload; owner invites a colleague by e-mail),
`a11y-responsive.spec.ts` (axe on 13 pages light/dark, keyboard, 375 px without horizontal scroll, RTL), `console-errors.spec.ts` (no JS error / CSP violation),
`smart-match.spec.ts`, `stageflow.spec.ts` (search, apply, Kanban drag & drop, interview, messaging, notifications, moderation, command palette).

## 5. Coverage (JaCoCo, `mvn verify`, lines)
Critical logic: `auth` 93.5 %, `security` 91.9 %, `application` 92.1 %, `mail` 96.8 %, `matching` 95.9 %, `matching.text` 98.4 %, `config` 100 %;
below 80 %: `company` 68.3 %, `realtime` 69.5 %, `notification` 77.8 %. Whole backend 68.4 % lines / 57.6 % branches — low packages are admin listing endpoints,
analytics charts and the demo seeder, covered by E2E rather than unit tests. Full table: [AUDIT_REPORT_v1.1.0.md](AUDIT_REPORT_v1.1.0.md).
Frontend (Vitest, files loaded by tests): 77 % of lines. Vitest only measures files the tests import, so this is **not** whole-app coverage.

## 6. What is NOT automatically tested (be honest in interviews)
* Real SMTP providers (only Mailpit and a mocked `JavaMailSender`).
* Multi-instance behaviour (SSE fan-out, outbox double-send) — documented limits, not tested.
* Browsers other than Chromium; screen readers (axe catches many issues, not all).
* Load/performance tests (no k6/Gatling suite).
* GitHub Actions: the workflow files are valid YAML and every step was run locally in an equivalent way, but **they have not run on GitHub yet**
  (the repository is not pushed). Trivy could not run in the development container (its registry is blocked by the network policy).
