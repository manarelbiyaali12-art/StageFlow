# Security — StageFlow 1.2.0 (work in progress; see docs/AUDIT_REPORT_v1.2.0.md)

## Reporting a vulnerability
Please do **not** open a public issue. Contact the maintainer privately (see the GitHub profile of the repository owner) with steps to reproduce.
This is a portfolio / educational project: there is no bug bounty and no SLA, but reports are welcome and will be credited.

## Threat model (short)
| Asset | Threats considered | Main controls |
|---|---|---|
| Accounts & sessions | credential stuffing, token theft, session fixation, CSRF | BCrypt, DB-backed throttling, HttpOnly+SameSite cookies, CSRF double-submit, short access tokens (15 min), rotating refresh tokens with reuse detection |
| Students' personal data (profiles, CVs, messages) | IDOR, data leaks between companies, enumeration | ownership checks in every service, 404 for "not yours", private file storage with random names, no user enumeration on auth endpoints |
| Recruitment decisions | tampering by another company, illegal state changes | company-scoped queries, server-side state machine, audit log |
| Platform | XSS, injection, misconfiguration, vulnerable dependencies | Angular escaping + strict CSP, JPA parameters, prod guard, separate Actuator port, CI dependency scanning |

## OWASP Top 10:2025 mapping
| Risk | What StageFlow does | Evidence |
|---|---|---|
| A01 Broken Access Control | Role rules in `SecurityConfig`; ownership checks in services (student ↔ application, recruiter ↔ company); 404 instead of 403 for other people's resources; drafts/archived offers invisible (fixed IDOR in 1.1); team actions limited to owners | `AccessControlIntegrationTest`, `TeamIntegrationTest`, `RecruitmentPipelineIntegrationTest`, E2E `session-and-access.spec.ts` |
| A02 Security Misconfiguration | Prod profile + `ProductionGuard` (fail fast); Swagger closed in prod; Actuator on internal port 9091; security headers (CSP, HSTS, X-Frame-Options, Referrer-Policy, Permissions-Policy, nosniff); non-root, read-only containers | `ProductionGuardTest`, prod stack checks in `docs/DEPLOYMENT.md` |
| A03 Software Supply Chain Failures | Exact versions; `npm ci` with lockfiles; CI: `npm audit` (high+), Trivy (dependencies, Dockerfiles, secrets), CodeQL; third-party Action pinned by SHA | `.github/workflows/ci.yml`, `codeql.yml` (not yet run on GitHub) |
| A04 Cryptographic Failures | BCrypt (cost 12) for passwords; HS256 JWT with ≥ 48-char secret in prod; refresh/verification/reset/invitation tokens = 256 random bits, only SHA-256 stored; HTTPS + HSTS + Secure cookies in prod | `TokenHashingTest`, `AuthService` |
| A05 Injection | JPA/Spring Data parameters, Criteria API for search, no string-built SQL with user input; e-mail templates HTML-escape every value; Angular template escaping; strict CSP `script-src 'self'` | `EmailTemplatesTest`, E2E `console-errors.spec.ts` |
| A06 Insecure Design | Business invariants in entities (state machines), unique constraints (one application per offer/student), transactional outbox, single-use tokens with atomic consumption, last-owner rule | `ApplicationStatusTest`, `OfferStatusTest`, ADR-015…020 |
| A07 Authentication Failures | E-mail verification before login; throttling 5/15 min per e-mail+IP and 20 per e-mail (shared by all instances); generic answers for forgot/resend; password reset revokes all sessions; refresh reuse → family revoked; removed team members lose sessions immediately | `AuthFlowIntegrationTest`, `RefreshTokenConcurrencyIntegrationTest`, `LoginAttemptServiceTest` |
| A08 Software or Data Integrity Failures | Uploaded files: PDF magic-byte check, 5 MB cap, random storage names outside the web root; PDF parsing limited (6 pages, 60k chars, failures contained); Flyway checksums protect migration history | `ApiIntegrationTest`, `ResumeTextExtractorTest` |
| A09 Security Logging & Alerting Failures | Audit log for sensitive actions (status changes, moderation, team, token reuse); structured JSON logs in prod; e-mail addresses masked in logs; metrics on the internal port | `AuditService`, `EmailDispatcherTest.logsNeverContainTheFullAddress` |
| A10 Mishandling of Exceptional Conditions | Central `GlobalExceptionHandler` → RFC 9457 Problem Details without stack traces; DB constraint violations mapped to clear codes; e-mail failures retried, never lost; SSE errors closed cleanly | `GlobalExceptionHandler`, `EmailDispatcherTest` |

## Session design (1.1.0, revised in 1.2.0)
* Access token: JWT, 15 min, cookie `sf_at` scoped to `/api` (HttpOnly, SameSite=Lax, Secure in prod). Since 1.2.0 it carries a `sid` claim and is only accepted
  while that server-side session is alive (ADR-028): logout, password change/reset, device revocation, suspension and reuse detection end it immediately.
* Refresh token: opaque random value, 14 days, cookie `sf_rt` scoped to `/api/v1/auth` (HttpOnly, SameSite=Lax), stored as SHA-256 with a *family*. Each refresh rotates it inside
  `SELECT … FOR UPDATE`; a token rotated < 5 s ago (parallel tabs) gets an access token only, never a second refresh token; any other reuse revokes the whole session (ADR-015, ADR-029).
* CSRF: cookie `XSRF-TOKEN` + header `X-XSRF-TOKEN` on every state-changing request; the frontend re-primes the cookie if it is missing.
* Frontend never stores tokens: `localStorage` only holds `sf-session=1` (a hint to try a silent refresh) and UI preferences.

## Known limits (accepted, documented)
* SSE and the e-mail dispatcher assume a single backend instance (ADR-016, ADR-018).
* No MFA; no account lockout notification e-mail; no CAPTCHA (throttling only).
* A replay inside the 5-second refresh grace window is not detected, but yields only one non-renewable access token (ADR-029).
* **1.2.0 backend changes are written but not yet compiled or executed** (see `docs/AUDIT_REPORT_v1.2.0.md`).
* Sensitive-word filtering in Smart Match is a list, not a guarantee (see `docs/SMART_MATCH.md`).
* Dependency and CodeQL scans are configured but have not run on GitHub yet; Trivy did not run locally (network policy).
* No external penetration test has been performed.
