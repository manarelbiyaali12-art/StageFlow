# Architecture Decision Records (ADR)

Each decision: context → decision → consequences. Short, so they can be defended in an interview.

### ADR-001 — Modular monolith
**Context:** one developer/team, transactional workflows spanning modules. **Decision:** one Spring Boot app, packages by feature.
**Consequences:** simple deploy and debugging; boundaries kept clean so a module can be extracted later.

### ADR-002 — Versions (verified 27 Nov 2026)
Spring Boot **4.2.0** (GA 19 Nov 2026; Spring Framework 7, Spring Security 7, Hibernate 7, Jackson 3, JUnit 6 managed by the BOM),
Java **25 LTS**, Angular **22.3** with TypeScript **6.0**, Node **24 LTS** (Angular 22 also accepts Node ≥ 22.22.3), MySQL **8.4 LTS**,
springdoc-openapi **3.2.1**, Apache ECharts **6** via ngx-echarts **22**, Lucide icons. No alpha/beta/RC in the main stack.
MySQL 8.4 rather than 9.7 LTS: equally supported LTS line but wider support in tools and cheap hosting today.

### ADR-003 — JWT in HttpOnly cookies + CSRF double-submit
**Alternatives:** token in `localStorage` (readable by any XSS payload) or server sessions.
**Decision:** short access JWT (15 min) + opaque refresh token (14 days, hashed in DB, rotated, reuse detection), both HttpOnly, `SameSite=Lax`;
CSRF token cookie readable by Angular and echoed in a header (`csrf.spa()`).
**Consequences:** tokens are invisible to JavaScript; sessions are revocable server-side; CSRF protection is required (and in place).

### ADR-004 — Spring Security resource server instead of a JWT library
Spring Security's `NimbusJwtEncoder/Decoder` + `BearerTokenResolver` cover signing, validation and extraction with no extra dependency (no jjwt).

### ADR-005 — Roles as an enum, not a table
Three fixed roles with behaviour coded in the app. A `roles` table would add joins without flexibility we need. Fine-grained permissions would justify revisiting this.

### ADR-006 — Flyway owns the schema, Hibernate validates
Reproducible, reviewable migrations; `ddl-auto=validate` fails fast if entities and schema diverge (this caught a TINYINT/INTEGER mismatch during development).

### ADR-007 — Business invariants inside entities (rich domain model)
`Application.transitionTo(target, actor)` and `InternshipOffer.transitionTo(target, today)` refuse illegal moves whoever calls them; services orchestrate.

### ADR-008 — "Not yours" returns 404, not 403
Prevents enumeration (a recruiter cannot learn that application #42 exists at another company). 403 is reserved for role-level refusals.

### ADR-009 — Smart Match = transparent weighted rules (not "AI")
No outcome data exists yet to train or evaluate a model honestly. Weights are public, explanation is per criterion, sensitive attributes are excluded,
the score never filters candidates. A learned model is only considered with labelled data and an evaluation protocol (precision@k, bias audit).

### ADR-010 — One conversation per application
Scopes who can talk by construction (candidate ↔ offer's company), no generic "message anyone" surface to abuse. Admins don't read private messages.

### ADR-011 — Notifications persisted + polling (superseded by ADR-016 in 1.1.0)
Persistent rows are the source of truth; the UI polled the unread counter every 30 s. Since 1.1.0, SSE pushes them (ADR-016); polling stays as a 60 s fallback.

### ADR-012 — Signals + services instead of NgRx; custom SCSS design system instead of a UI kit
The app's state is mostly per page. Signals give fine-grained reactivity and zoneless change detection.
Design tokens in CSS custom properties give a distinctive look and real dark mode; Angular CDK provides accessibility primitives (overlay, dialog, menu, drag & drop) without imposing a visual style.

### ADR-013 — Lucide icons imported one by one
`@lucide/angular` registered all ~1,900 icons in the initial bundle (≈475 KB). Icons are now taken from the tree-shakable `lucide` package and
registered by name (`scripts/gen-icons.py` regenerates the list), shrinking the initial bundle from 805 KB to 454 KB.

### ADR-014 — Demo data is fictional, flagged and opt-in
`DEMO_MODE=true` seeds a fixed, reproducible dataset only on an empty database; the API exposes `/meta.demoMode` and the UI shows a "Demo data" banner.
Emails use `@demo.stageflow.dev`; resumes are generated PDFs labelled "FICTIONAL DEMO RESUME" (PDFBox, since 1.1.0). No real people, companies or CVs.

---

## StageFlow 1.1.0 decisions

### ADR-015 — Refresh-token rotation: row lock + 10-second grace window
**Problem.** Two tabs (or a page with parallel requests) can refresh with the same refresh token at the same time. In 1.0 the loser saw a revoked
token and the server treated it as a replay: the whole token family was revoked and the user was logged out (false positive).
MySQL REPEATABLE READ made it worse: the loser's snapshot did not even see the winner's update.
**Decision.** `SELECT … FOR UPDATE` on the token row (`RefreshTokenRepository.findByTokenHashForUpdate`) serialises concurrent refreshes; the loser then reads
the committed state. A token revoked with reason `ROTATED` **less than 10 s ago** is a benign race: the request gets a fresh token of the same family.
Any other reuse (older, or revoked for another reason) = replay → the family is revoked with reason `REUSE_DETECTED` and an audit event is written.
**Proof.** `RefreshTokenConcurrencyIntegrationTest` (8 parallel threads on real MySQL).
**Trade-off.** A stolen token replayed within 10 s of a legitimate rotation is not detected; the window is short and documented.
**Update 1.2.0:** the benign-race branch no longer mints a second refresh token and the window is 5 s — see ADR-029.

### ADR-016 — Real time with Server-Sent Events (not WebSocket/STOMP)
| Criterion | SSE (`SseEmitter`) | Raw WebSocket | STOMP over WebSocket |
|---|---|---|---|
| Direction needed | server → browser only ✔ | both | both |
| Auth | normal cookies + Spring Security filter chain ✔ | handshake only, custom | handshake + broker config |
| Through Nginx/Caddy | plain HTTP, `proxy_buffering off` ✔ | Upgrade headers | Upgrade headers |
| Browser reconnect | built into `EventSource` ✔ | manual | library |
| Multi-instance | needs a broker later (same for all) | same | external broker relay |
| Extra dependencies | none ✔ | none | spring-messaging, client lib |
StageFlow only pushes *notifications, unread counts and new messages* (sending a message is a normal POST). SSE fits exactly, reuses the security chain and
needs no new dependency. Events are published **after commit** (`@TransactionalEventListener(AFTER_COMMIT)`): a rolled-back action never reaches a browser.
Limits: max 5 streams per user, 25 s heartbeat; **single instance** — with several backend instances, an event only reaches users connected to the instance
that produced it (next step: publish through MySQL polling or Redis pub/sub; the 60 s polling fallback already bounds the delay).

### ADR-017 — Brute-force protection stored in MySQL (not Redis, not memory)
1.0 used an in-memory map: lost on restart and per instance (an attacker spreads attempts over instances). 1.1 stores counters in `login_throttle`
(one atomic `INSERT … ON DUPLICATE KEY UPDATE` per failure, keys = SHA-256 of `email|ip` and `email`, no raw e-mail/IP stored).
Limits: 5 failures per e-mail+IP and 20 per e-mail in 15 minutes. Redis would be faster but is a new piece of infrastructure to run and secure;
login is not a hot path, MySQL handles it easily. Revisit if login traffic grows by orders of magnitude.

### ADR-018 — Transactional outbox for e-mails
E-mails are inserted in `email_outbox` **in the same transaction** as the business change, then a scheduled dispatcher sends them (one short transaction per
e-mail, retries after 1, 5, 30, 120 min, then `FAILED`). No e-mail for a rolled-back action; no lost e-mail when SMTP is down; `dedup_key` (UNIQUE) makes
reminder/digest jobs idempotent. Preferences (`notification_preferences`) are checked when queuing; account e-mails (verification, reset, invitation) are always sent.
Multi-instance: two dispatchers could pick the same row (it would be sent twice); next step `SELECT … FOR UPDATE SKIP LOCKED`. Documented, not hidden.

### ADR-019 — Single-use hashed tokens for e-mail verification, password reset and invitations
Raw tokens (256 random bits, URL-safe) only exist in the e-mail; the database stores SHA-256. Consumption is an atomic conditional UPDATE
(`used_at IS NULL AND expires_at > now`), so a token works once even under concurrency. Verification 24 h, reset 30 min, invitation 7 days.
Responses to "forgot password" / "resend verification" are identical whether the account exists or not (no user enumeration); per-user rate limits (60 s, 5/h).
Accounts created before 1.1.0 are marked verified by V3 (nobody locked out — verified by an upgrade test on a real 1.0.0 database).

### ADR-020 — Recruiting teams: roles inside the company, last-owner rule, sessions revoked on removal
`company_members.member_role` = OWNER / RECRUITER. Only owners invite, change roles, remove members and edit the company. The last owner cannot be demoted or
removed (the company would become unmanageable). Removing a member revokes all their refresh tokens (`MEMBERSHIP_REMOVED`) so access stops at once, not when the 14-day refresh token expires.
Every team action is audited. All queries are scoped by company id (no IDOR between companies — `TeamIntegrationTest`).

### ADR-021 — Actuator on a separate management port
Health, info and Prometheus metrics live on port 9091 (own security chain), never published by Docker; the public port answers 401/403 on `/actuator/**`.
Prometheus scrapes it over the internal network. Avoids exposing internals through the reverse proxy by mistake.

### ADR-022 — Production guard (fail fast)
With `SPRING_PROFILES_ACTIVE=prod` the app refuses to start if the JWT secret is the dev default or shorter than 48 characters, cookies are not `Secure`,
demo mode is on, or `APP_BASE_URL` is not `https://`. A misconfigured deployment stops immediately instead of running insecurely.

### ADR-023 — i18n at runtime with typed dictionaries (not `@angular/localize` builds)
`@angular/localize` produces one build per language (3 deployments or URL prefixes) and needs extraction tooling. StageFlow uses typed dictionaries
(`en.ts` defines `TranslationKey`; `fr.ts`/`ar.ts` are typed `Record<TranslationKey, string>`, so **a missing translation is a compile error**), a pure `t` pipe,
the language stored in `localStorage` and applied before bootstrap (`<html lang dir>`), `LOCALE_ID` for dates/numbers, and a page reload on change
(pure pipes stay pure, no change-detection cost). RTL relies on CSS logical properties. Limits: server-generated texts (match explanations, e-mails) are English —
the UI says so and isolates them with `lang="en" dir="ltr"`.

### ADR-024 — Still no NgRx (re-evaluated in 1.1.0)
New shared state in 1.1: the session (`AuthStore`), notifications (`NotificationsStore`) and the realtime connection (`RealtimeService`). Each has one owner and
a handful of signals; no cross-feature state graph, no time-travel need. NgRx would add actions/reducers/effects boilerplate for no observable benefit.
Revisit if several features start writing the same state (e.g. offline mode, collaborative editing).

### ADR-025 — Smart Match 2.0: local hybrid (rules + TF-IDF), not an external LLM / embedding API
Options compared (details in [SMART_MATCH.md](SMART_MATCH.md)):
| | Local TF-IDF in Java (chosen) | Spring AI + embedding API | Python service (sentence-transformers) |
|---|---|---|---|
| Works offline / without paid API | ✔ | ✘ (or a local model server) | ✔ |
| CV data leaves the server | never ✔ | sent to a provider ✘ | stays in your infra |
| New infrastructure | none ✔ | API key, quotas, costs | 2nd runtime, image (~1–2 GB), API, monitoring |
| Explainability | exact shared terms ✔ | opaque vectors | opaque vectors |
| Semantic depth | lexical + synonyms dictionary | high | high |
The v1 rules engine is **kept unchanged**; the hybrid re-weights it to 80 points and adds 20 points of text similarity, so every point stays explainable and text
can never dominate. Recruiters keep the rules-only score (CV text never silently influences hiring). A `MATCHING_MODE=rules` switch restores pure v1 behaviour.
The extension point for neural embeddings later is `SemanticAnalyzer` (swap the vectoriser), once real outcome data exists to prove it helps.

### ADR-026 — Evaluate only on real decisions, never with invented metrics
`/api/v1/admin/matching/evaluation` computes a ROC AUC between the stored score and recruiters' shortlisting decisions, **only** when there are at least 20 positive and
20 negative decisions; otherwise it answers `INSUFFICIENT_DATA` and shows no number. Caveats are returned with the result (anchoring: recruiters saw the score;
recruiter judgement can be biased; no sensitive attributes are collected so group fairness cannot be measured).

### ADR-027 — Strict Content-Security-Policy
`script-src 'self'`: the inline theme script moved to `theme-init.js` and critical-CSS inlining (which injects an inline `onload` script) is disabled — the global
stylesheet is only 14 KB. `style-src` keeps `'unsafe-inline'` because Angular injects component styles at runtime (styles cannot execute code).
Verified: the whole E2E suite (including a "no console error / no CSP violation" test) passes against the Nginx image with the CSP.

## StageFlow 1.2.0 decisions

### ADR-028 — Revocable access tokens: server-side sessions + `sid` claim
**Problem.** In 1.1.0 a logout, a password reset or a revoked device killed the refresh token only: an access token already issued stayed valid until it
expired (up to 15 min). Only account suspension was immediate, because `AuthUserConverter` reloads the user on every request.
**Options studied.** (1) Token versioning on `users` (one integer; revokes everything, cannot revoke a single device). (2) Deny-list of token ids
(grows, needs cleanup, must be checked on every request anyway). (3) Server-side session table + `sid` claim (revokes one device or all; also gives
the "active sessions" screen). (4) Very short access tokens (1–2 min): more refreshes, still not immediate.
**Decision.** Option 3. Table `user_sessions` (Flyway V7): one row per login; its id is the refresh-token `family_id` **and** the `sid` claim. The JWT
converter checks, on every authenticated request, that the session is not revoked (one primary-key lookup, no entity loaded; fail-closed).
Revocation = `UPDATE user_sessions` + revoke the refresh family, in one transaction (`SessionService`). Triggers: logout, revoke one/other/all sessions,
password change (other sessions), password reset, admin suspension, membership removal, refresh-token reuse.
**Cost / honesty.** JWT is no longer purely stateless: +1 indexed PK lookup per request (on top of the user lookup that already existed). Not measured yet —
see `docs/AUDIT_REPORT_v1.2.0.md` (load tests are still to do). Access tokens issued by 1.1.0 carry no `sid`: they are accepted until they expire (≤ 15 min)
so the upgrade logs nobody out; V7 turns every live refresh family into a session.
**Privacy.** Only a coarse, language-neutral device label ("Chrome · Windows") is stored. No IP, no raw User-Agent.
**Not done.** Revoking an SSE stream when its session ends (SSE authenticates at connect time) — tracked in BACKLOG.

### ADR-029 — Concurrent refresh: the loser gets an access token only
**Problem.** ADR-015 kept the grace window, but the loser received a *new refresh token*. A stolen token replayed in the window therefore produced a second live
refresh token (a way to keep the session alive).
**Decision.** Keep the row lock and the conditional claim. Inside the window (now **5 s**) the loser receives only a fresh access token for the same session and
**no** `Set-Cookie` for the refresh token: the winner's response already installs the browser's single refresh cookie (cookies are shared by all tabs).
Outside the window, reuse revokes the whole session (`REUSE_DETECTED`, audited), including the access tokens.
**Residual risk (documented, not eliminated).** An attacker who replays a stolen token within 5 s of a legitimate rotation obtains one 15-minute access token for that
session; they cannot renew it, and any later replay of an old token revokes the session. Removing the window entirely would need the client to
serialise refreshes across tabs (Web Locks / BroadcastChannel) — a possible future hardening, not required for correctness.
**Proof.** `RefreshTokenConcurrencyIntegrationTest` (8 threads: exactly one refresh cookie is issued) and `SessionManagementIntegrationTest`.
**Status:** written, **not yet executed** (no Maven/MySQL available when this was written).

### ADR-030 — Lock order `user_sessions` → `refresh_tokens` (deadlock prevention)
**Problem found while reviewing checkpoint 1.** Refresh rotation locked the token row (`SELECT … FOR UPDATE`) and then updated the session row (`touch`);
revocation updated the session row and then the token rows. Opposite orders on the same two rows = a classic deadlock (MySQL would roll one back → HTTP 500).
**Decision.** One global rule: *any transaction touching both tables locks/updates `user_sessions` first, `refresh_tokens` second.*
Refresh now peeks the family id without a lock, locks the session row (`findByIdForUpdate`), then locks the token row. Revocations already updated sessions
before tokens; the scheduled purge was reordered (sessions, then tokens); login inserts the session before the token.
**Side effects.** All refreshes of one session serialise on its session row (they already serialised on the token row). Different sessions are independent.
**Proof (to run):** `SessionLockOrderIntegrationTest` — 25 rounds of 3 refreshes + 1 revoke in parallel, asserts no 5xx. A passing run is evidence, not a proof of absence.
**Status:** written, not yet executed.

### ADR-031 — Idle sessions and realtime streams end with their session
* A session is *live* only if it is not revoked **and** its last refresh is younger than the refresh-token lifetime. The session list and the refresh path use this
  rule, so an abandoned device disappears without waiting for the purge job. Access tokens need no extra rule: they live 15 min and are re-checked on every request.
* Closing SSE streams: `SessionService` publishes `SessionsRevokedEvent`; `SessionRevocationListener` closes the matching streams **after commit**
  (`SseHub.closeSession/closeUser`). The browser's automatic reconnect then receives 401 and the normal re-login flow applies.
* Limit: single instance only (ADR-016). In a multi-instance deployment the event would have to be broadcast; documented, not built.
* Limit: a pre-1.2.0 stream (no session id) cannot be targeted by session and is closed only by user-wide revocation or its 30-minute timeout.

### ADR-032 — Personal-data lifecycle: export, deletion with grace period, anonymisation, retention
**Decision.** (1) Export is a fixed, user-scoped set of queries returning JSON; third-party content (recruiter notes) is excluded and the exclusion is listed in the file.
(2) Deletion = password-confirmed request → 14-day cancellable grace period (`stageflow.privacy.deletion-grace-days`) → daily job anonymises (no hard delete: other users' pipelines,
statistics and conversation structure must keep working). Files are deleted only after the DB transaction commits. (3) Retention windows are configuration, batch deletes of 2 000 rows, 0 disables.
**Alternatives.** Hard-delete cascade (breaks recruiters' data and statistics); delete immediately without grace (no recovery from mistakes or hijacked sessions); soft-delete flag only (keeps the personal data).
**Why JdbcTemplate:** the operation spans ten tables and must not load entities; each statement is scoped by the user id from the validated token. Schema: V8.
**Limits:** see docs/PRIVACY.md §3 (backups, no confirmation e-mail yet). Status: written; integration test written, **not executed**.

### ADR-033 — E-mail outbox: lease claim, content scrubbing, honest delivery guarantee
**Found by review.** Two dispatchers could read the same PENDING row and both send it; delivered messages kept their body (with live verification/reset links) forever.
**Decision.** (1) Before sending, a dispatcher *claims* the row with a conditional `UPDATE … SET claimed_until = now+2 min WHERE status='PENDING' AND (claimed_until IS NULL OR claimed_until < now)`;
exactly one wins. SMTP runs outside any DB transaction; the outcome is recorded in a short transaction. (2) `markSent()` erases `body_text`/`body_html`; FAILED rows are scrubbed after 7 days;
rows are deleted after 30/90 days. (3) Logs keep masked addresses and abbreviated error text, never bodies.
**Guarantee, stated honestly: AT-LEAST-ONCE.** If the process dies after SMTP accepted a message but before the row is marked SENT, the lease expires and the mail is sent again. Exactly-once delivery is
impossible with SMTP and a separate database. Duplicate *enqueueing* is prevented by `dedup_key` (unique); a simultaneous double enqueue with the same key can still raise a unique-violation in the second
transaction (known limit, backlog: `INSERT IGNORE`).
**Accepted risk:** PENDING bodies are stored in clear until sent (seconds in normal operation). Alternative (store the token only and render at send time) is a larger change, backlog.
**Verified:** `OutboxEmail` logic executed with JPA stubs (scrub, 5-attempt backoff → FAILED). Lease claim: integration test written, not executed.
