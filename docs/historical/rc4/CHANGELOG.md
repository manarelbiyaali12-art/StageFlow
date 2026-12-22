## RC4 — stabilization and optional private OCR

- Context-aware skill extraction regression fixes in Java and Python.
- Strict session-id validation and revised revoked-token integration test.
- Real Java-to-Python OCR transport, opt-in private Compose overlay.
- Lazy messaging routes, public offer robots handling, validation evidence and report collector.
- Full build and deployment remain unverified. See RC4_STATUS.md.

# RC2 — 11 décembre 2026

- Concepts expérimentaux : 68 concepts, exclusion conservatrice de clauses négatives ou de certains objectifs d’apprentissage du profil ; tests C27/C28.
- Mise à jour locale du corpus TF-IDF après commit d’une modification, transition, modération ou expiration d’offre.
- Conservation de la ligne `offer_skills` lorsque le caractère obligatoire change, pour éviter le conflit potentiel d’unicité.
- PDF : validation PDFBox après scan et avant stockage, rejet des fichiers invalides, chiffrés et sans page ; compensation sur rollback et suppression après commit.
- Garde de production : refus d’un scanner désactivé et d’un Swagger public.
- Landing : recherche mot-clé/ville, traductions FR/EN/AR des sections et retouches responsive/accessibles.
- Windows : contrôle Compose, délai maximal, arrêt sans suppression, reset démo avec confirmation explicite.
- Tests isolés exécutés, dictionnaires type-checkés ; Maven, Angular, Docker et E2E non validés. Aucun modèle entraîné, aucune vidéo RC2 ni déploiement.

---

# 3.0 RC1 — 2026-12-11

- Concept matching opt-in, EN/FR/AR, absolute cosine, rule fallback.
- CV scan via ClamAV INSTREAM, required by production profile.
- Isolated Java checks and synthetic benchmark; full build and deployment not verified.

# Changelog

All notable changes to StageFlow. Format inspired by [Keep a Changelog](https://keepachangelog.com/); versions follow [SemVer](https://semver.org/).

## [Launch Candidate] — 2026-12-11 (not a validated 2.0 final release)
- Retains the complete checkpoint 2 implementation and all eight original migrations.
- Public landing shows real latest offer data when available, with graceful loading, empty and error states; adds CSS depth, reduced-motion support and direct CTAs. Removes public developer footer links.
- Paginated company directory, grouped open-offer counts, deterministic ordering, literal keyword search, explicit retry and cancellation of stale detail/search requests.
- Opt-in database-backed sitemap and robots endpoints, private route noindex, offer metadata, one-time production administrator bootstrap with no default secret.
- New offline and JUnit tests, start/validation scripts, launch documentation and presentation media.
- Offline Java, TypeScript syntax and configuration checks only; Maven/Angular/E2E integration blocked. No public deployment or load measurements.

## [1.2.0-wip] — checkpoint 2 (not the final 1.2.0)

Added since checkpoint 1 — database: Flyway **V8** (V7 is frozen).
- **Security review fixes:** lock order sessions → tokens to prevent refresh/revoke deadlocks (ADR-030); idle sessions are dead and unlisted (ADR-031);
  realtime (SSE) streams are closed after a session is revoked (ADR-031); `ConcurrentModificationException` found and fixed in `SseHub` by executing its logic.
- **Privacy:** data export, password-confirmed account deletion with a cancellable grace period, irreversible anonymisation, configurable retention job (ADR-032, docs/PRIVACY.md).
- **Email outbox:** lease claim between dispatchers, body erased after sending, honest at-least-once guarantee (ADR-033).
- **Frontend:** Web-Lock serialisation of refreshes across tabs; Settings → Security gains "Your data" (export) and "Delete my account"; Inter/Manrope **self-hosted** (production build no longer needs the internet, CSP no longer allows Google).
- Docs: PRIVACY, THREAT_MODEL, TROUBLESHOOTING, PERFORMANCE (honest: no backend measurement yet). Versions aligned to 1.2.0 (pom `1.2.0-SNAPSHOT`, compose image tag, README badge).

## [1.2.0-wip] — checkpoint 1

Database: Flyway **V7** (`user_sessions`), additive. V1–V6 untouched.

### Security
- **Access tokens are now revocable** (ADR-028): `sid` claim + server-side session check. Logout, password reset/change, device revocation, suspension,
  team removal and refresh-token reuse end the access token immediately (1.1.0: up to 15 min later).
- **Refresh grace window hardened** (ADR-029): 10 s → 5 s, and the concurrent-refresh loser no longer receives a second refresh token.
- New: active-session list, revoke one / others / all, change password (`/api/v1/account/**`, any role), with a Settings → Security screen (EN/FR/AR).
- Privacy: sessions store only a coarse device label, never IP or raw User-Agent.

### Fixed
- Frontend: icon registry was missing icons used by new screens → `monitor` added (the production build does not catch a missing icon; a unit test did).

### Verification status
- Verified: Angular build, 42 Angular unit tests, `DeviceLabel` (run directly with a JDK).
- **Written but NOT compiled/executed:** all Java changes and the new integration tests (no Maven Central / Docker / MySQL in the authoring environment).

## [1.1.0] — 2026-11-27 — "Production Ready & Engineering Excellence"

Database: Flyway **V3 → V6**, all additive. Upgrade from 1.0.0 verified on a real 1.0.0 database (no data loss, nobody locked out).

### Fixed (bugs found in 1.0.0)
- **Session expiry did not redirect** to the login page: `refresh()` cleared the user before the interceptor checked whether a session existed. Now
  `handleSessionLost()` redirects to `/login?expired=1&returnUrl=…` on protected pages only; also when the session dies during app start-up. Regression tests added.
- **Concurrent refreshes logged users out** (two tabs → false "token reuse" → whole family revoked), worsened by MySQL REPEATABLE READ snapshots.
  Now `SELECT … FOR UPDATE` + 10 s grace window for benign races; real replays still revoke the family.
- **IDOR:** draft/archived offers were readable by id, could be favourited, matched and reported. Now only publicly visible offers are reachable.
- In-memory login throttle (lost on restart, per instance) → MySQL-backed, shared by all instances.
- Lost `XSRF-TOKEN` cookie caused 403 on refresh/login → the frontend re-primes it (`csrfInterceptor`).
- Mobile header overflowed by 59 px (language selector) → moved into the mobile menu.
- Accessibility (axe, WCAG 2.2 AA): text/accent contrast, underlined links in text, 24 px targets, accessible names matching labels, focus trap in the command palette.
- Admin statistics loaded whole tables → aggregate queries.
- Weekly digest linked to a non-existent `/settings/notifications` route.
- Docker backend healthcheck targeted the public port (Actuator now lives on 9091).
- Duplicate e-mail / duplicate application races now return clear 409 codes (constraint names mapped).

### Added
- **E-mail verification** (24 h single-use links), **resend** with 60 s cooldown, **forgot / reset password** (30 min, all sessions revoked), generic answers (no user enumeration).
- **Transactional e-mail outbox** with retries (1/5/30/120 min), deduplication, masked logs; **notification preferences** per category; **interview reminders** (24 h before);
  opt-in **weekly digest** of recommended offers. HTML templates with escaping. Mailpit in Docker Compose for development.
- **Recruiting teams:** invite by e-mail, accept as new or existing user, roles OWNER/RECRUITER, change role, revoke, remove (sessions revoked), last-owner rule, audit trail.
- **Real-time notifications and messages** with Server-Sent Events (after commit), live indicator, automatic reconnection, polling fallback.
- **Internationalisation EN / FR / AR** with language selector, persistence, RTL layout, localized dates/numbers; translations checked at compile time.
- **Smart Match 2.0** (local, no external AI): CV text extraction (PDFBox), skill dictionary with 124 EN/FR synonyms, TF-IDF similarity, hybrid score
  (rules 80 % + text 20 %) with explanations; v1 rules engine kept unchanged; recruiters keep the rules-only score; `MATCHING_MODE=rules` switch;
  admin **evaluation** on real decisions (ROC AUC only with ≥ 20/20 decisions). Demo CVs are now real (fictional) PDFs.
- Settings page (language, theme, e-mail preferences); Team page; account pages (check e-mail, verify, forgot, reset, accept invitation).
- Frontend: loading / error (with retry) / empty states on dashboards; keyboard alternative to Kanban drag & drop ("Move to…" menu).
- Production: `prod` Spring profile + **ProductionGuard** (refuses dev secrets, non-Secure cookies, demo mode, http base URL); Actuator + Prometheus metrics on an
  internal management port; structured JSON logs; `docker-compose.prod.yml` (Caddy HTTPS, internal data network, read-only non-root containers, log rotation,
  optional Prometheus + Grafana); backup/restore scripts (bash + PowerShell); strict Content-Security-Policy.
- CI: JaCoCo coverage, frontend coverage, E2E on the Docker stack, npm audit, Trivy, CodeQL, reports as artifacts (**not yet run on GitHub**).
- Docs: SECURITY.md, CHANGELOG.md, docs/DEPLOYMENT.md, docs/TESTING.md, docs/SMART_MATCH.md, docs/LEARNING_GUIDE_CONCEPTS.md, 13 new ADRs (015–027),
  updated architecture, database (EXPLAIN), API (94 endpoints) and UML (21 Mermaid diagrams, all parse-checked).

### Changed
- Frontend: TypeScript `strict` + `strictTemplates` + `strictStandalone`; 29 components split into `.ts/.html/.scss`; admin pages split into one folder per page.
- Registration no longer logs the user in before e-mail verification (`201 {verificationRequired: true}`).
- Backend image no longer installs curl (healthcheck uses bash `/dev/tcp`); runs as uid 10001. Frontend image: `nginx-unprivileged` (uid 101, port 8080).
- Dev compose binds MySQL (3307) and Mailpit (8025) to localhost only.
- Critical-CSS inlining disabled (needed for `script-src 'self'`; the global stylesheet is 14 KB).

### Tests
Backend 95 (64 unit + 31 integration on MySQL 8.4 via Testcontainers) · Frontend 35 (Vitest) · E2E 28 (Playwright + axe). All passing at release time.

## [1.0.0] — 2026-11-26
Reference implementation: landing, auth (JWT cookies, refresh rotation, CSRF), student / recruiter / admin workspaces, offers with lifecycle, search,
profiles & resumes, applications with Kanban / timeline, interviews, notifications (polling), messaging, favorites, analytics, Smart Match v1 (explainable rules),
skill gap, recommendations, moderation, audit log, Docker Compose, GitHub Actions, UML, learning guide.
