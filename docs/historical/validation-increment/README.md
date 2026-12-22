> **RC3 CONSOLIDÉE — NO-GO production.** Consulter [CONSOLIDATION_STATUS.md](CONSOLIDATION_STATUS.md) et [docs/RC3_CONSOLIDATION.md](docs/RC3_CONSOLIDATION.md). Les informations ci-dessous relatives aux versions précédentes sont historiques.

# StageFlow 3.0 — AI Recruitment Intelligence | RC2

**État : release candidate non compilée intégralement. Ne pas publier en production.**

RC2 est construite exclusivement à partir de RC1. Voir [audit RC2](FINAL_AUDIT_REPORT.md), [checklist](DELIVERY_CHECKLIST.md) et les nouvelles preuves dans `deliverables/validation/rc2/`. Les vidéos, captures, rapports PDF/DOCX, présentations et logs hors du sous-dossier `rc2` sont historiques ; ils ne représentent pas une recette de RC2. Les instructions et résultats historiques ci-dessous ne doivent pas être attribués à RC2.

---

> **StageFlow 3.0 RC1 — AI Recruitment Intelligence Platform** : lire [RELEASE_V3.md](RELEASE_V3.md) pour les modifications, activation, preuves et limites. Le reste du README décrit la base historique.

> **Launch Candidate — 11 December 2026:** this branch preserves checkpoint 2 and adds public discovery/SEO, first-admin provisioning, UI refinements, robust search and company pagination. Integrated build and deployment are not verified. Read [START_HERE.md](START_HERE.md), [PUBLIC_LAUNCH.md](docs/PUBLIC_LAUNCH.md) and [FINAL_AUDIT_REPORT.md](FINAL_AUDIT_REPORT.md) before real use. The screenshots and historical test figures below describe earlier versions, not a new test run.

<div align="center">

<img src="frontend/public/favicon.svg" width="72" alt="StageFlow logo" />

# StageFlow

**Your talent. Your future. Your flow.**

A full-stack internship platform: explainable smart matching for students, a drag-and-drop recruitment studio for companies,
and a moderated back-office — built with **Angular 22**, **Spring Boot 4.2 (Java 25)** and **MySQL 8.4**.
**v1.1.0** adds e-mail verification & password reset, recruiting teams, real-time notifications (SSE), EN/FR/AR with RTL,
a local hybrid Smart Match 2.0, WCAG 2.2 AA fixes and a production-ready Docker setup — see the [CHANGELOG](CHANGELOG.md).

![Angular](https://img.shields.io/badge/Angular-22.3-DD0031?logo=angular&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2.0-6DB33F?logo=springboot&logoColor=white)
![Java](https://img.shields.io/badge/Java-25%20LTS-007396?logo=openjdk&logoColor=white)
![MySQL](https://img.shields.io/badge/MySQL-8.4%20LTS-4479A1?logo=mysql&logoColor=white)
![Tests](https://img.shields.io/badge/tests-95%20backend%20·%2035%20frontend%20·%2028%20E2E-0C7D6E)
![Version](https://img.shields.io/badge/version-1.2.0--dev-3A36B0)
![License](https://img.shields.io/badge/license-MIT-lightgrey)

</div>

![StageFlow landing page](docs/screenshots/01-landing.png)

> **Academic subject:** *Conception et développement d'une plateforme web de gestion des offres de stage et de suivi des candidatures.*
> The demo environment uses **fictional** companies, people and offers — flagged in the UI by a "Demo data" banner.

---

## Why StageFlow?

Internship hunting is scattered across LinkedIn posts, WhatsApp groups and e-mails. Students lose track of their applications and never
know *why* they are (not) a fit; small companies sort PDFs in spreadsheets. StageFlow turns every application into a **visible, traceable flow**.

| For students — *Career workspace* | For companies — *Recruitment studio* | For admins — *Back-office* |
|---|---|---|
| Guided onboarding, skills with levels, PDF resumes | Company page with team, culture, benefits | Platform KPIs & growth charts |
| Server-side search with 10 filters, saved searches history | Multi-step offer editor with preview | Suspend / reactivate accounts (sessions revoked) |
| **Smart Match** score with per-criterion explanation | Offer lifecycle: draft → published ⇄ paused → closed → archived | Verify companies |
| 4-step application with resume snapshot | **Drag & drop pipeline** with optimistic UI + rollback | Moderate offers & handle reports |
| Tracker: list · table · kanban · timeline | Candidate drawer: profile, explained match, notes, timeline | Skills & categories catalog |
| Interview hub with calendar, confirm / reschedule | Interview scheduling, calendar, reschedule requests | Append-only audit log |
| Career DNA radar + Skill Gap Analyzer + project ideas | Funnel, time-to-first-response, offer performance | |
| Saved offers with expiry reminders, messages, notifications | Messages with candidates, notifications | |

Plus: light/dark mode, collapsible sidebar, **Ctrl+K command palette**, breadcrumbs, skeletons, empty states, toasts, responsive layouts.

**New in 1.1.0:** e-mail verification & password reset · recruiting teams (invite, roles, remove) · live notifications and messages (SSE) ·
e-mail notifications with preferences, interview reminders and an opt-in weekly digest · English / Français / العربية (RTL) ·
Smart Match 2.0 reads your CV (locally) and explains what you have in common with each offer · keyboard alternative to drag & drop ·
loading / error / empty states everywhere · settings page.

## Screenshots

| | |
|---|---|
| ![Student dashboard](docs/screenshots/03-student-dashboard.png) | ![Offer with Smart Match](docs/screenshots/04-offer-detail-match.png) |
| **Student dashboard** — real stats, recommendations with reasons | **Offer detail** — explainable match (6 weighted criteria) |
| ![Recruiter pipeline](docs/screenshots/09-recruiter-pipeline.png) | ![Candidate drawer](docs/screenshots/10-candidate-drawer.png) |
| **Recruitment pipeline** — CDK drag & drop, server-validated moves | **Candidate drawer** — profile, match, timeline, notes |
| ![Career insights dark](docs/screenshots/08-career-insights-dark.png) | ![Recruiter dashboard dark](docs/screenshots/11-recruiter-dashboard-dark.png) |
| **Career insights** — Career DNA & skill gap (dark mode) | **Recruiter analytics** — funnel & weekly volume |

| ![Smart Match 2.0](docs/screenshots/17-smart-match-2-panel.png) | ![Arabic RTL](docs/screenshots/18-student-dashboard-ar-rtl.png) |
| **Smart Match 2.0 (1.1)** — rules 80 + text similarity 20, shared terms | **العربية (1.1)** — full RTL layout |

More: [settings FR dark](docs/screenshots/19-settings-fr-dark.png) · [team](docs/screenshots/20-recruiter-team.png) · [admin evaluation](docs/screenshots/21-admin-matching-evaluation.png) ·
[check e-mail](docs/screenshots/22-check-email.png) · [mobile AR](docs/screenshots/23-mobile-landing-ar.png) · [tracker kanban](docs/screenshots/05-tracker-kanban.png) · [timeline](docs/screenshots/06-application-timeline.png) · [interview hub](docs/screenshots/07-interview-hub.png) ·
[offer editor](docs/screenshots/12-offer-editor.png) · [command palette](docs/screenshots/13-command-palette-dark.png) · [admin](docs/screenshots/14-admin-overview.png) · [mobile](docs/screenshots/15-mobile-landing.png)

## Smart Match — explainable by design

```
v1 rules  = skills(55) + field(10) + study level(10) + location & work mode(10) + internship type(10) + availability(5)
v2 hybrid = v1 rules × 0.8  +  20 × text similarity (TF-IDF between your profile/CV and the offer, as a percentile among open offers)
```

- Every point is traceable to a criterion; the text part lists the **terms you share** with the offer and skills found in your CV but missing from your profile.
- Computed **inside StageFlow** (PDFBox + TF-IDF + a 124-entry synonym dictionary): no CV ever leaves the server, no external AI service.
- Recruiters see the **rules-only** score; text similarity is a discovery aid for students. Never uses photo, name, age, gender or origin; sensitive words are removed before comparing texts; never rejects anyone automatically.
- Evaluation is honest: the admin page computes ROC AUC on **real** shortlisting decisions only, and shows nothing below 20/20 decisions. No accuracy figure is claimed.
  Details, limits and alternatives (Spring AI, Python service): [docs/SMART_MATCH.md](docs/SMART_MATCH.md).

## Architecture

```mermaid
flowchart LR
  A["Angular 22 SPA<br/>Signals · RxJS · CDK · ECharts · i18n"] -- "HTTPS · JSON<br/>HttpOnly JWT cookies + CSRF" --> B["Spring Boot 4.2 API /api/v1<br/>Security · JPA · Validation · Flyway"]
  B -. "Server-Sent Events" .-> A
  B -- "Hibernate 7 / JDBC" --> C[("MySQL 8.4 LTS")]
  B --> D[("Private resume storage")]
  B -- "transactional outbox" --> E[("SMTP · Mailpit in dev")]
```

Modular monolith, packaged **by feature** (`auth`, `student`, `company`, `internship`, `application`, `interview`, `matching`, `messaging`,
`notification`, `mail`, `realtime`, `favorite`, `analytics`, `admin`). Details: [ARCHITECTURE.md](docs/architecture/ARCHITECTURE.md) · [UML](docs/uml/UML.md) ·
[Database](docs/database/DATABASE_SCHEMA.md) · [API](docs/api/API_DOCUMENTATION.md) · [Design system](docs/design/DESIGN_SYSTEM.md) · [Decisions (27 ADRs)](docs/DECISIONS.md) ·
[Security](SECURITY.md) · [Testing](docs/TESTING.md) · [Deployment](docs/DEPLOYMENT.md).

### Security highlights
- BCrypt(12) passwords, e-mail verification, login throttling stored in MySQL (works across instances), no account enumeration.
- 15-min JWT + rotating refresh tokens (hashed, row-locked rotation, reuse detection revokes the family) — **both in HttpOnly cookies**.
- Single-use hashed tokens for verification, reset and invitations; password reset and team removal revoke sessions.
- Production guard refuses insecure settings; Actuator on an internal port; strict CSP; non-root read-only containers. OWASP mapping: [SECURITY.md](SECURITY.md).
- CSRF double-submit token, `SameSite=Lax`, CSP & anti-framing headers.
- Role rules per URL **and** ownership checks per resource (another company's data → 404).
- PDF uploads: size limit, magic-byte check, random names, stored outside public folders, served as attachments.
- State machines for offers and applications enforced inside the entities.

## Tech stack (versions verified Nov 2026)

| Layer | Choice |
|---|---|
| Frontend | Angular 22.3 (standalone, zoneless, Signals, new control flow), TypeScript 6.0, SCSS design tokens, Angular CDK (drag-drop, overlay, dialog, menu), Apache ECharts 6, Lucide icons |
| Backend | Java 25 LTS, Spring Boot 4.2.0, Spring MVC, Spring Data JPA / Hibernate 7, Spring Security 7 (OAuth2 resource server, Nimbus JWT), Bean Validation, Flyway, Spring Mail, Actuator + Micrometer Prometheus, springdoc-openapi 3.2.1, Apache PDFBox 3.0.8 |
| Database | MySQL 8.4 LTS (utf8mb4, UTC), migrations V1–V6 |
| Tests | JUnit 6, Mockito, AssertJ, Spring MockMvc, **Testcontainers (MySQL)**, JaCoCo 0.8.16 · Vitest (+ coverage-v8) · Playwright 1.63 + axe-core |
| DevOps | Docker multi-stage images (non-root), Docker Compose (dev + prod), Nginx unprivileged 1.30, Caddy 2.10 (HTTPS), Mailpit 1.34, optional Prometheus 3.8 + Grafana 12.4, GitHub Actions (CI, Trivy, CodeQL) |

## Run it

### Option A — Docker (everything in one command)

```powershell
copy .env.example .env     # then set a real JWT_SECRET (≥ 32 chars)
docker compose up --build
```

Open **http://localhost:8081** · Swagger UI: http://localhost:8081/swagger-ui.html · **Mailpit (all e-mails): http://localhost:8025** · MySQL (Workbench): `localhost:3307`.

Production (HTTPS with Caddy, no demo data, backups, monitoring): see [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md).

### Option B — Local development (Windows)

Prerequisites: JDK 25, Node 24 LTS, Docker Desktop (for MySQL), Git.

```powershell
# 1. MySQL and Mailpit (fake SMTP server: e-mails at http://localhost:8025)
docker run -d --name sf-mysql -e MYSQL_ROOT_PASSWORD=root -e MYSQL_DATABASE=stageflow -e MYSQL_USER=stageflow -e MYSQL_PASSWORD=stageflow -p 3306:3306 mysql:8.4
docker run -d --name sf-mailpit -p 1025:1025 -p 8025:8025 axllent/mailpit:v1.34
```

```powershell
# 2. Backend (http://localhost:8080) — DEMO_MODE seeds fictional data on an empty DB
cd backend
$env:DEMO_MODE="true"; mvn spring-boot:run
```

```powershell
# 3. Frontend (http://localhost:4200, proxies /api to 8080)
cd frontend
npm install
npm start
```

### Demo accounts (fictional — password `StageFlow2026`)

| Role | Email |
|---|---|
| Student | `amina.student@demo.stageflow.dev` (also `youssef.`, `salma.`, `mehdi.`, `adam.`…) |
| Recruiter | `sofia.recruiter@demo.stageflow.dev` (Atlas Fintech), `yasmine.recruiter@…` (Nordwave Analytics) |
| Admin | `admin@demo.stageflow.dev` |

The login page offers one-click demo buttons when demo mode is on. Demo accounts are pre-verified; a **new** account must click the link
received in Mailpit before logging in.

## Tests

```powershell
cd backend;  mvn verify                            # 95 tests (64 unit + 31 integration on real MySQL via Testcontainers) + JaCoCo report
cd frontend; npx ng test --watch=false --coverage  # 35 tests: session regression, guards, CSRF, validators, i18n, components
cd e2e;      npm ci; npx playwright test           # 28 Playwright tests (journeys, SSE, e-mails via Mailpit, axe a11y, RTL) on a fresh demo DB
```
What is and is not tested: [docs/TESTING.md](docs/TESTING.md).

## Project structure

```
stageflow/
├── backend/            Spring Boot API (package-by-feature), Flyway migrations, tests, Dockerfile
├── frontend/           Angular SPA (core / layouts / shared / features), Nginx config, Dockerfile
├── e2e/                Playwright end-to-end tests
├── deploy/             Caddyfile, Prometheus and Grafana configuration (production)
├── scripts/            backup / restore (bash + PowerShell), icon generator
├── docs/               cahier des charges, backlog, UML, database, API, architecture, design system, decisions, Smart Match,
│                       testing, deployment, learning guides (FR), audit report, LinkedIn kit, screenshots
├── .github/workflows/  CI (tests, coverage, E2E on Docker, Trivy, npm audit) and CodeQL
├── docker-compose.yml       development: MySQL + Mailpit + backend + frontend
├── docker-compose.prod.yml  production: Caddy (HTTPS) + frontend + backend + MySQL (+ optional monitoring)
├── SECURITY.md · CHANGELOG.md · PROJECT_STATUS.md · ROADMAP.md
```

## Learn from it

This repository doubles as a course: [docs/LEARNING_GUIDE.md](docs/LEARNING_GUIDE.md) (French + Darija) rebuilds StageFlow lesson by lesson —
objectives, concepts, files, Windows commands, tests, common errors, and interview questions. [docs/LEARNING_GUIDE_CONCEPTS.md](docs/LEARNING_GUIDE_CONCEPTS.md)
explains 28 concepts (Java, TypeScript, HTTP, Spring, JPA, Security, JWT, Angular, RxJS, Signals, tests, Docker, CI/CD, architecture) in 14 points each,
follows one request **line by line** from an Angular click to MySQL and back, and maps every skill to the files that demonstrate it.

## Status & honesty

See [PROJECT_STATUS.md](PROJECT_STATUS.md) and the [1.1.0 audit report](docs/AUDIT_REPORT_v1.1.0.md): each item is marked **implemented & verified**,
**implemented but not verified** (e.g. GitHub Actions has not run on GitHub yet, no public deployment), or **not implemented** — nothing is hidden.

## License

MIT — see [LICENSE](LICENSE).
