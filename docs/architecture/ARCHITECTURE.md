# StageFlow — Architecture

## 1. Big picture: three tiers, one modular monolith

```mermaid
flowchart LR
  A["Angular 22 SPA<br/>(browser)"] -- "HTTPS · JSON · HttpOnly cookies · X-XSRF-TOKEN" --> B["Spring Boot 4.2 API<br/>/api/v1 (:8080)"]
  B -. "SSE /api/v1/stream<br/>(notifications, messages)" .-> A
  B -- "Spring Data JPA → Hibernate → JDBC" --> C[("MySQL 8.4")]
  B --> D[("Private file storage<br/>(resumes)")]
  B -- "outbox dispatcher (SMTP)" --> E[("Mailpit (dev) /<br/>SMTP provider (prod)")]
  M["Prometheus (optional)"] -- ":9091 internal" --> B
```

- **Presentation tier:** Angular renders the UI in the browser. It never talks to MySQL and never holds a token (cookies are HttpOnly).
- **Application tier:** Spring Boot enforces security and business rules. **It is the single source of truth**: Angular guards are UX only.
- **Data tier:** MySQL with constraints that back up the rules (UNIQUE, FK, CHECK).

**Why a modular monolith and not microservices?** One team, one deployable, transactions that span modules (apply = application + history + notification in one transaction).
Microservices would add network calls, distributed consistency, and DevOps cost with no benefit at this scale. The code is organised **by feature** with
clear boundaries, so a module (e.g. `matching`) could be extracted later if it ever needs to scale independently.

## 2. Backend layout (package by feature)

```
backend/src/main/java/dev/stageflow/
├── StageFlowApplication.java      entry point (@SpringBootApplication)
├── config/        OpenAPI, Clock, storage/app properties, ProductionGuard (prod fail-fast)
├── security/      2 filter chains (API + management port), JWT, cookie resolver, principal, DB-backed login throttle, token hashing
├── shared/        exceptions + Problem Details handler, PageResponse, slug util
├── user/          User entity, Role, repository
├── auth/          register / verify e-mail / login / refresh (locked rotation + grace) / logout / forgot+reset password / me
├── catalog/       skills & categories (reference data)
├── company/       companies, team members (OWNER/RECRUITER), invitations, RecruiterContext
├── student/       profile, skills, resumes, FileStorageService, PDF text extraction (+ backfill job)
├── internship/    offers, lifecycle state machine, search Specifications, expiry job
├── application/   applications, status state machine, history, notes, student & recruiter services
├── interview/     interview planning & responses
├── matching/      Smart Match: v1 rules engine (pure), hybrid 2.0 (text/ TF-IDF, skill dictionary), recommendations, skill gap, weekly digest, evaluation
├── messaging/     conversations per application, messages
├── notification/  persistent notifications (+ e-mail via outbox, + realtime event)
├── mail/          transactional outbox, dispatcher with retries, templates, notification preferences
├── realtime/      SSE hub (SseEmitter), after-commit listener, /api/v1/stream
├── favorite/      saved offers + expiry reminders
├── analytics/     dashboards (student, recruiter, admin, public)
├── admin/         moderation, reports, catalog admin, audit log
└── demo/          fictional demo dataset (only with DEMO_MODE=true)
```

Inside each module: **Entity** (persistence model) → **Repository** (data access) → **Service** (business rules, `@Transactional`) → **Controller** (HTTP ↔ DTO).
DTOs are Java `record`s: immutable, explicit, and they guarantee we never serialise an entity (no password hash or lazy proxy leaks, no infinite JSON loops).

### Layer responsibilities

| Layer | Does | Never does |
|---|---|---|
| Controller | HTTP mapping, `@Valid`, principal extraction, status codes | business decisions, SQL |
| Service | rules (ownership, transitions, duplicates), transactions, orchestration (notifications, audit) | HTTP concerns |
| Entity | its own invariants (`Application.transitionTo`, `InternshipOffer.isOpenForApplications`) | call repositories |
| Repository | queries (derived, JPQL, Specifications, `@EntityGraph`) | business rules |

### Dependency injection
Every collaborator is injected **by constructor** (no field `@Autowired`): dependencies are explicit, fields are `final`, classes are testable
with plain `new` + Mockito. Circular dependencies are avoided by keeping the dependency graph one-directional
(controllers → services → repositories; cross-module calls go "downwards", e.g. `application` uses `matching`, never the reverse).

### Transactions
A service method is one unit of work (`@Transactional`). `readOnly = true` for queries (Hibernate skips dirty checking).
`spring.jpa.open-in-view=false`: lazy loading outside a transaction is forbidden, so every view is built inside the service as a DTO.

## 3. Security architecture

```mermaid
flowchart TB
  R[HTTP request] --> PORT{"port 9091?"}
  PORT -- yes --> MGMT["management chain: health/info/prometheus only"]
  PORT -- no --> CORS --> CSRF["CSRF filter<br/>(XSRF-TOKEN cookie vs X-XSRF-TOKEN header)"]
  CSRF --> BT["BearerTokenAuthenticationFilter<br/>CookieBearerTokenResolver reads sf_at"]
  BT --> JWT["NimbusJwtDecoder: signature HS256, exp, iss"]
  JWT --> CONV["AuthUserConverter: reload user, reject SUSPENDED"]
  CONV --> AUTHZ["authorizeHttpRequests: /me/** STUDENT, /recruiter/** RECRUITER, /admin/** ADMIN"]
  AUTHZ --> CTRL[Controller] --> SVC["Service: resource ownership checks (404 if not yours)"]
```

| Threat | Mitigation |
|---|---|
| Password theft / brute force | BCrypt(12); same error for unknown email / wrong password; throttling stored in MySQL (5 per e-mail+IP, 20 per e-mail / 15 min) — shared by all instances |
| Unverified / fake e-mail | login refused until the e-mail is verified (single-use hashed token, 24 h) |
| XSS stealing tokens | Tokens in **HttpOnly** cookies; Angular escapes interpolations by default; CSP header on the API |
| CSRF (cookies are sent automatically) | `SameSite=Lax` + double-submit token (`csrf.spa()`) on every mutating request |
| Stolen refresh token | Rotation under `SELECT … FOR UPDATE`; reuse > 10 s after rotation revokes the whole family (parallel tabs tolerated) |
| Forgotten password | single-use reset token (30 min), generic answers (no enumeration), all sessions revoked after reset |
| Privilege escalation | ADMIN cannot be self-registered; role rules per URL + ownership checks per resource |
| Suspended user with a valid JWT | Converter reloads the user on every request; refresh tokens revoked on suspension |
| IDOR (reading others' data) | Every query is scoped to the caller (student profile id / company id); "not yours" = 404 |
| SQL injection | JPA parameters / Criteria API only — no string-concatenated SQL |
| Malicious uploads | Size limit, `%PDF-` magic-bytes check, random UUID names, stored outside public dirs, served as attachment with `nosniff` |
| Secrets in Git | All secrets from env vars (`.env`, never committed); dev defaults only; prod profile refuses dev secrets (`ProductionGuard`) |
| Exposed internals | Actuator only on internal port 9091; Swagger closed in prod |

## 4. Frontend layout

```
frontend/src/app/
├── app.config.ts / app.routes.ts   providers (router, HttpClient + csrf + auth interceptors, icons, charts, i18n LOCALE_ID) and lazy routes
├── core/      api/ (typed services + models + labels), auth/ (store, interceptors, guards, session policy), realtime/ (SSE client), ui/ (toast, theme, palette, meta)
├── i18n/      en.ts (source + TranslationKey type), fr.ts, ar.ts (compile-checked), t / td pipes, RTL
├── layouts/   public layout (navbar/footer) and app shell (sidebar, topbar, breadcrumbs)
├── shared/    design-system components: offer card, score ring, chart (ECharts), timeline, calendar, dialogs, messages view…
└── features/  public/, auth/, student/, recruiter/, admin/  — one lazy chunk per page
```

**State management:** Angular **Signals** in small services (`AuthStore`, `CatalogStore`, `NotificationsStore`, `RealtimeService`) — enough for this app.
NgRx would add boilerplate without solving a real problem here (no complex cross-page shared state) — re-evaluated in 1.1.0, see ADR-024.
Each page loads its data with `loadState()` (loading / error / empty / data signals) and shows `sf-error-state` with a retry button on failure.

**Session handling (1.1.0 fix):** the auth interceptor refreshes once on 401 (one shared request for parallel 401s, `shareReplay`), replays the original request,
and only when the refresh fails calls `AuthStore.handleSessionLost()`, which redirects to `/login?expired=1&returnUrl=…` **only on protected pages**.
In 1.0, `refresh()` cleared the user first, so the "session expired" redirect (which checked the user) never fired — see `auth.interceptor.spec.ts`.

**RxJS is used where streams matter:** debounced search (`debounceTime`, `distinctUntilChanged`, `switchMap` to cancel stale requests),
HTTP composition (`forkJoin`, `switchMap`), and the single shared refresh in the interceptor (`shareReplay`).

## 5. Data flow of one click (Apply)

1. `ApplyDialogComponent.submit()` → `StudentApi.apply()` builds a `POST`.
2. `HttpClient` adds `X-XSRF-TOKEN`; the browser attaches the `sf_at` cookie.
3. `authInterceptor` passes it through (and would refresh on 401).
4. Spring Security: CSRF ✓ → JWT ✓ → user ACTIVE ✓ → role STUDENT ✓.
5. `ApplicationController.apply()` deserialises JSON into `ApplyRequest` and validates it (`@Valid`).
6. `StudentApplicationService.apply()` checks the offer is open, no duplicate, resume ownership; snapshots the PDF; computes the match.
7. Repositories → Hibernate generates `INSERT`s → MySQL commits one transaction (application + history + notifications).
8. The service returns a DTO; Jackson serialises it; `201 Created`.
9. The Observable emits; the dialog closes; a toast appears; the router shows the timeline.

## 6. Asynchronous flows (1.1.0)

```mermaid
sequenceDiagram
  participant S as Service (e.g. status change)
  participant DB as MySQL (same transaction)
  participant L as RealtimeListener (AFTER_COMMIT)
  participant H as SseHub
  participant D as EmailDispatcher (@Scheduled 5 s)
  S->>DB: UPDATE application + INSERT history + INSERT notification + INSERT email_outbox
  S-->>L: publish NotificationCreated (Spring event)
  DB-->>L: commit
  L->>H: send "notification" + "unread-count" to the user's open streams
  D->>DB: SELECT due PENDING ids (index ix_email_outbox_due)
  D->>D: send via SMTP (own short transaction per e-mail)
  D->>DB: mark SENT, or attempts+1 and next_attempt_at (1/5/30/120 min), or FAILED
```
Scheduled jobs: e-mail dispatcher (5 s), interview reminders (15 min, 24 h before, `reminder_sent_at`), weekly digest (Monday 07:00 UTC, opt-in, dedup per ISO week),
offer expiry, token/throttle purge, resume text backfill (10 min).

## 7. Evolution path

- Several backend instances: SSE fan-out through Redis pub/sub or MySQL polling; outbox claiming with `FOR UPDATE SKIP LOCKED` (ADR-016, ADR-018).
- Files: move `FileStorageService` behind an interface and add an S3-compatible implementation.
- Search at scale: MySQL FULLTEXT index on title/summary, then a dedicated search engine if ever needed.
- Smart Match: neural embeddings (local model) only once real outcome data shows the lexical model misses relevant offers (docs/SMART_MATCH.md).
