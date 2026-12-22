# Threat model (STRIDE-lite) — StageFlow 1.2.0 checkpoint 2

Scope: browser SPA ↔ Spring Boot API ↔ MySQL, files on disk, SMTP. Single instance, behind Nginx or Caddy (TLS).
Status column: ✅ mitigated and covered by a test that was **executed**, 🟡 mitigated in code / test written but **not executed yet** (no Maven/MySQL in the authoring environment), ⬜ not mitigated.

| # | Threat | Asset | Mitigation | Status |
|---|---|---|---|---|
| T1 | Stolen access token keeps working after logout / password reset | session | `sid` claim + server-side session check on every request (ADR-028) | 🟡 |
| T2 | Stolen refresh token replay | session | rotation + atomic claim + family/session revocation on reuse; 5 s grace gives an access token only (ADR-029); Web-Lock serialisation in the SPA | 🟡 backend / ✅ SPA unit tests |
| T3 | Deadlock between refresh and revoke (availability) | API | single lock order sessions → tokens (ADR-030) | 🟡 |
| T4 | IDOR on sessions (revoke someone else's) | session | ownership in the query, 404 for foreign ids | 🟡 |
| T5 | Brute force of login / current password / deletion password | accounts | shared throttle per e-mail+IP and per e-mail | 🟡 (relies on correct forwarded-IP config — verify behind your proxy) |
| T6 | CSRF | state-changing calls | cookie `SameSite=Lax` + double-submit XSRF header | ✅ SPA interceptor tests / 🟡 server |
| T7 | XSS | tokens, data | HttpOnly cookies, CSP `script-src 'self'`, Angular escaping, self-hosted fonts (CSP no longer allows Google) | 🟡 (no automated XSS scan yet) |
| T8 | Sensitive links left in the outbox | e-mail bodies | body erased on send; failed bodies erased after 7 days (ADR-033) | ✅ unit logic run / 🟡 DB |
| T9 | Duplicate e-mails with several dispatchers | users | lease claim; at-least-once (never "exactly once") | 🟡 |
| T10 | Personal data kept after the user leaves | privacy | export, deletion → anonymisation, retention job | 🟡 |
| T11 | CV access by the wrong person | CVs | file access goes through the API with ownership checks (to re-audit module by module — backlog) | ⬜ audit pending |
| T12 | Realtime stream outliving the session | session | streams closed after commit of a revocation (ADR-031) | ✅ hub logic run / 🟡 wiring |
| T13 | Leak through logs | secrets/PII | e-mails masked, no bodies/tokens logged | 🟡 review only |
| T14 | Dependency vulnerabilities | supply chain | `npm audit` / OWASP dependency-check / Trivy in CI | ⬜ not run yet |
| T15 | Backup restores deleted people | privacy | documented gap | ⬜ |
| T16 | Multi-instance deployment breaks SSE/session assumptions | availability | single instance is the supported topology (ADR-016) | documented |

Out of scope for now: DDoS, physical access, compromised host, malicious admin.
