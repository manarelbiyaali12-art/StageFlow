# Audit report — StageFlow v1.2.0 (CHECKPOINT 2, not final)

> Cumulative status. Legend: ✅ implemented **and verified by a command that was run** · 🟡 implemented, **not verified** · ⬜ not implemented · 🚫 blocked by environment.
> Nothing is claimed as verified unless the command and result are listed.

## 0. Environment (re-checked for checkpoint 2)
| Capability | Result | Consequence |
|---|---|---|
| Maven Central (`repo.maven.apache.org`, `repo1.maven.org`) | **unreachable** (HTTP 000) | 🚫 the Spring Boot backend still cannot be compiled or tested here |
| Docker / MySQL / Testcontainers | not available | 🚫 integration tests, Flyway V7/V8 on MySQL, JaCoCo, Docker, backups, k6: not run |
| apt mirror | reachable | JDK 21 installed; Ubuntu ships only Spring 4.x (`javax`), not Spring Boot 4, so it cannot replace Maven |
| npm registry | reachable | Angular build/tests run; `@fontsource` installed |
| What I did instead | small **stub harnesses** that compile and run the *real* source of dependency-light classes (`DeviceLabel`, `SseHub`, `OutboxEmail`) against minimal stand-ins for Spring/JPA | verifies logic, **not** wiring, SQL or annotations |

**To unblock the main goal (compile + test the backend):** allow `repo.maven.apache.org` (and `repo1.maven.org`) in this environment's network settings, or run on your machine:
`cd backend && mvn -B verify` (needs JDK 21, Maven 3.9+, Docker for Testcontainers). Please send me the first error if any.

## 1. The seven points you asked me to re-check
| Point | Finding | Action | Status |
|---|---|---|---|
| Deadlock: refresh vs revoke lock order | **Real risk.** Refresh locked the token row then updated the session row; revocation did sessions then tokens (opposite orders) | one lock order *sessions → tokens* everywhere, incl. purge (ADR-030); regression test `SessionLockOrderIntegrationTest` | 🟡 |
| Expired sessions | **Gap.** No expiry: an idle device stayed listed until the 12-hourly purge | live = not revoked and last refresh younger than the refresh-token lifetime; list and refresh use it (ADR-031) | 🟡 |
| SSE after revocation | **Gap.** Streams authenticate at connect time and stayed open | `SessionsRevokedEvent` → listener closes streams after commit (`SseHub.closeSession/closeUser`) | ✅ hub logic executed (found and fixed a `ConcurrentModificationException`); 🟡 event wiring |
| V7 compatibility with old sessions | Backfill turns live refresh families into sessions (nobody logged out); 1.1.0 access tokens have no `sid` and are accepted ≤ 15 min; a family without a session row is refused (fail-closed). **V7 is frozen**; all further schema changes are in V8 | `PrivacyLifecycle…`/`SessionLockOrder…` include a "no session row → 401" test | 🟡 migration never run on MySQL |
| Residual risk of the grace window | An attacker replaying a stolen token within 5 s of a legit rotation gets one 15-min access token, no refresh token | SPA now serialises refresh across tabs with Web Locks and does not rotate twice (so in browsers with Web Locks the window is almost never used); server window kept for other clients | ✅ 4 SPA tests; 🟡 server |
| Google Fonts dependency | **Real defect:** production `ng build` needed the internet; also a third-party request (IP leak) and a wider CSP | self-hosted Inter/Manrope via `@fontsource`; Google removed from `index.html` and CSP | ✅ production build succeeds offline; 8 woff2 emitted |
| Version/doc consistency | pom said 1.1.0, README badge 1.1.0, compose tags 1.1.0, SECURITY title 1.1.0, UML mentioned 10 s | aligned (pom `1.2.0-SNAPSHOT`); ADR-015 annotated, not rewritten | ✅ grep-verified; `package.json` stays `0.0.0` (unchanged since 1.1.0) |
| (found) `LICENSE` file | The archive contains an **MIT `LICENSE` and an MIT declaration in `OpenApiConfig`**, although you asked that the licence be *your* decision | left untouched; **please decide before publishing** (GITHUB_PUBLISHING_GUIDE will explain the options) | ⚠ your decision |

## 2. Done so far (cumulative)
| Area | Result | Status |
|---|---|---|
| Revocable access tokens, sessions list/revoke, change password | cp1 | 🟡 backend; ✅ SPA |
| Lock order, idle sessions, SSE closing | cp2 | see §1 |
| Export / deletion / anonymisation / retention | `privacy/*`, V8, SPA section | 🟡 backend; ✅ SPA (3 tests) |
| Email outbox lease + scrub | `mail/*`, V8 | ✅ entity logic run; 🟡 DB |
| Self-hosted fonts, Web-Lock refresh | frontend | ✅ |
| Docs | ADR-028…033, PRIVACY, THREAT_MODEL, TROUBLESHOOTING, PERFORMANCE, CHANGELOG, BACKLOG, DB schema | ✅ written (diagrams not yet regenerated) |

## 3. Measured numbers
| Metric | v1.1.0 | checkpoint 2 |
|---|---|---|
| Angular unit tests | 35 | **49 pass** (`ng test`) |
| Angular coverage (loaded files only) | 77.46 % lines | 74.55 % lines at 46 tests (measured before the last 3 tests); not re-measured; whole-project coverage still not measured |
| Initial bundle | 536.52 / 135.63 kB | 546.05 / 137.74 kB (incl. CSS; fonts are separate files) |
| Production build offline | fails (fonts) | **succeeds** |
| Backend tests | 95 (claimed, not reproduced) | 🚫 not run; new Java tests written: 30 new test methods across 7 files (plus an extended concurrency test), none executed |

## 4. Not started / remaining mandatory work
OWASP pass module by module (T11 CV access, IDOR on every controller, mass assignment, Actuator); Angular `@defer`/lazy dictionaries; admin & backend-message i18n with structured codes;
WCAG/axe; MySQL EXPLAIN & index review; Smart Match 2.1 + evaluation architecture; JaCoCo/backend coverage; Playwright multi-browser; k6 scripts; Docker/Compose review; CI hardening (SHA pins, Trivy, audit);
monitoring dashboards & correlation ids; backup/restore scripts testing; deployment guide; UML refresh; **the whole learning curriculum**, `BUILD_STAGEFLOW_FROM_SCRATCH.md`, `SKILLS_MATRIX.md`, `GITHUB_PUBLISHING_GUIDE.md`; screenshots.
Optional (P5): MFA, OCR, embeddings — deliberately not started.
