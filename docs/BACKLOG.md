# Product Backlog — StageFlow

Legend — **Priority:** V1 = Professional MVP · V2 = Premium · V3 = Advanced. **Status:** ✅ done & verified · 🟡 partial · ⬜ not started.
"Verified" means covered by an automated test or exercised end-to-end in a browser during development (see PROJECT_STATUS.md).

## Epic A — Authentication & accounts

| ID | User story | Acceptance criteria | Prio | Status |
|---|---|---|---|---|
| A1 | As a visitor, I want to create a student or recruiter account | Email unique (409), password ≥10 chars letters+digits (400), ADMIN impossible (400), recruiter creates their company | V1 | ✅ |
| A2 | As a user, I want to log in and stay logged in safely | HttpOnly cookies, 15-min JWT, silent refresh with rotation, identical error for unknown email/wrong password, 5 attempts / 15 min | V1 | ✅ |
| A3 | As a user, I want to log out | Refresh family revoked, cookies cleared | V1 | ✅ |
| A4 | As an admin, I want suspended users to lose access immediately | Next API call → 401; refresh tokens revoked | V1 | ✅ |
| A5 | As a user, I want to verify my email and reset my password | Token by e-mail, single use, expiry | V2 | ✅ 1.1 (`AuthFlowIntegrationTest`, E2E `account.spec.ts`) |
| A6 | As a company owner, I want to invite colleagues and manage their roles | Invite by e-mail (7 days), OWNER/RECRUITER, revoke, remove ⇒ sessions revoked, last owner protected | V2 | ✅ 1.1 (`TeamIntegrationTest`, E2E) |
| A7 | As a user, I want my session to survive parallel tabs but a stolen token to be detected | Locked rotation, 10 s grace, family revoked on replay | V1 | ✅ 1.1 (`RefreshTokenConcurrencyIntegrationTest`) |

| A8 | As a user, I want to see my active sessions and end any of them | List (coarse device, created, last active, current); revoke one / all others / all; foreign id → 404; access token dies with its session | V1 | 🟡 1.2 written (`SessionManagementIntegrationTest`, `security-settings.component.spec.ts`); backend **not yet executed** |
| A9 | As a user, I want to change my password while signed in | Current password required, other sessions ended, this one kept, 400 (not 401) when wrong | V1 | 🟡 1.2 written, backend not yet executed |
| A10 | As a user, I want my data exported / my account deleted | JSON export, deletion request with grace period, anonymisation, retention job | V2 | 🟡 1.2 cp2 written (`PrivacyLifecycleIntegrationTest`, SPA tests ✅); backend **not executed**; confirmation e-mail ⬜ |
| A12 | Outbox hardening | lease claim, body scrub, retention | V2 | 🟡 cp2 written; logic run with stubs ✅; DB tests not executed; `INSERT IGNORE` for dedup ⬜ |
| A11 | As a user, I want TOTP two-factor authentication | QR enrolment, recovery codes, admin policy | V3 | ⬜ not started (P5, after P0–P3) |

## Epic B — Profiles

| ID | Story | Criteria | Prio | Status |
|---|---|---|---|---|
| B1 | As a student, I want a guided onboarding I can resume later | 5 steps + finish, each step saved immediately | V1 | ✅ |
| B2 | As a student, I want to manage education, preferences, links and visibility | Validated URLs, completeness checklist & % | V1 | ✅ |
| B3 | As a student, I want to rate my skills 1–5 | Catalog search, unique per skill | V1 | ✅ |
| B4 | As a student, I want to upload PDF resumes | PDF signature check, ≤5 MB, ≤5 files, download, delete | V1 | ✅ |
| B5 | As a recruiter, I want a public company page | Description, culture, benefits, team, open offers, brand color | V1 | ✅ |
| B6 | As a recruiter, I want to invite colleagues to my company | Invitation flow | V2 | ⬜ (data model supports N recruiters; seeded demo company has 2) |

## Epic C — Offers

| ID | Story | Criteria | Prio | Status |
|---|---|---|---|---|
| C1 | As a recruiter, I want to create an offer in steps with preview | Step validation, skills must-have/nice-to-have, draft save | V1 | ✅ |
| C2 | As a recruiter, I want a controlled lifecycle | Only allowed transitions shown and accepted (422 otherwise); confirmation for close/archive | V1 | ✅ |
| C3 | As a recruiter, I want to duplicate an offer | Copy as DRAFT with new deadline | V1 | ✅ |
| C4 | As the system, I want overdue offers to expire | Hourly job → EXPIRED; applying refused anyway after deadline | V1 | ✅ |
| C5 | As a visitor, I want to search with filters, sort and pagination | Server-side; URL reflects filters; debounce; reset; result count; history | V1 | ✅ |
| C6 | As a visitor, I want similar offers | Same category / shared skills | V2 | ✅ |

## Epic D — Applications

| ID | Story | Criteria | Prio | Status |
|---|---|---|---|---|
| D1 | As a student, I want to apply in 4 steps | Profile check, resume choice/upload, letter, review; 201 | V1 | ✅ |
| D2 | As a student, I must not apply twice or to a closed offer | 409 / 422, DB UNIQUE as safety net | V1 | ✅ (unit + integration tests) |
| D3 | As a student, I want list/table/kanban/timeline views | Filters by status & text | V1/V2 | ✅ |
| D4 | As a student, I want to withdraw | Confirmation, reason optional, recruiter notified | V1 | ✅ |
| D5 | As a recruiter, I want a drag & drop pipeline | Only legal columns accept the card, optimistic UI + rollback, confirm decisions, history + notification + audit | V2 | ✅ (E2E test) |
| D6 | As a recruiter, I want a candidate panel | Profile, live explained match, timeline, internal notes, resume download, message | V2 | ✅ |

## Epic E — Interviews & communication

| ID | Story | Criteria | Prio | Status |
|---|---|---|---|---|
| E1 | As a recruiter, I want to schedule/edit/cancel/complete interviews | Online ⇒ https link, on-site ⇒ address; cancel last ⇒ back to SHORTLISTED | V2 | ✅ |
| E2 | As a student, I want to confirm or request another slot | Recruiters notified | V2 | ✅ |
| E3 | As a user, I want a calendar view | Month grid + agenda | V2 | ✅ |
| E4 | As a user, I want a notification center | Persistent, unread counter, mark read/all | V2 | ✅ (live via SSE since 1.1; 60 s polling fallback) |
| E5 | As a student/recruiter, I want messaging per application | Participants only; admins excluded | V3 | ✅ |
| E6 | As a user, I want real-time notifications | SSE push | V3 | ✅ 1.1 (E2E `realtime-team.spec.ts`; single instance) |
| E7 | As a student, I want reminders before saved offers expire | Once per offer, 3 days before | V2 | ✅ |
| E8 | As a student, I want a weekly digest e-mail | opt-in, once per ISO week, unsubscribe link | V3 | ✅ 1.1 (opt-in rather than opt-out: no unsolicited e-mail) |
| E9 | As a user, I want e-mail notifications I can control | per-category preferences, retries, dedup, interview reminder 24 h before | V2 | ✅ 1.1 (`NotificationIntegrationTest`, `EmailDispatcherTest`) |

## Epic F — Smart features

| ID | Story | Criteria | Prio | Status |
|---|---|---|---|---|
| F1 | Smart Match score 0–100 with explanation | Public weights, per-criterion points, matched/missing skills, suggestions, no sensitive data | V2 | ✅ (6 unit tests) |
| F2 | Recommendations with reasons | Excludes already-applied offers | V2 | ✅ |
| F3 | Skill Gap Analyzer | Demand over open offers (in the student's field when ≥3 offers) | V2 | ✅ |
| F4 | Career DNA radar | Average level per skill family; not a psychological test | V3 | ✅ |
| F5 | Career roadmap | Project ideas from missing skills (templates) | V3 | 🟡 (ideas generated; no goal tracking yet) |
| F6 | Text-based matching (Smart Match 2.0) | Local (no external AI), explainable, ≤ 20 points, rules kept, recruiters see rules only, honest evaluation | V3 | ✅ 1.1 lexical TF-IDF + synonyms (`docs/SMART_MATCH.md`); neural embeddings ⬜ until real outcome data exists |

## Epic G — Administration & analytics

| ID | Story | Prio | Status |
|---|---|---|---|
| G1 | Admin dashboard (users, companies, offers, applications, growth) | V1 | ✅ |
| G2 | Suspend / reactivate accounts with reason | V1 | ✅ |
| G3 | Verify companies | V1 | ✅ |
| G4 | Moderate offers & handle reports | V1 | ✅ |
| G5 | Manage skills & categories | V1 | ✅ |
| G6 | Audit log | V1 | ✅ |
| G7 | Recruiter analytics (funnel, response time, offer performance) | V2 | ✅ |
| G8 | Student dashboard stats computed from real data | V1 | ✅ |

## Epic H — Quality & delivery

| ID | Story | Status |
|---|---|---|
| H1 | Backend unit + integration tests (Testcontainers MySQL) | ✅ 95 tests + JaCoCo |
| H2 | Frontend unit tests (Vitest) | ✅ 35 tests + coverage |
| H3 | E2E tests (Playwright) | ✅ 28 tests incl. axe accessibility, SSE, e-mails |
| H4 | Docker images + Compose | ✅ built and run locally |
| H5 | GitHub Actions CI | 🟡 extended (coverage, E2E on Docker, Trivy, npm audit, CodeQL) — written, **not yet run on GitHub** |
| H6 | Cloud deployment with HTTPS + backups + monitoring | 🟡 production compose (Caddy HTTPS, backups, Prometheus/Grafana) verified locally; no public host yet |
| H7 | Internationalisation (FR, AR/RTL) | ✅ 1.1 student/recruiter/public UI, settings, auth, Smart Match; 🟡 admin area and server explanations in English |
| H8 | Accessibility WCAG 2.2 AA | ✅ 1.1 axe: 0 serious/critical on 13 pages (light/dark); keyboard alternative to drag & drop; 🟡 no screen-reader session |
