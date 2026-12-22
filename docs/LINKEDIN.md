# Portfolio & LinkedIn kit

> ⚠️ Publish only what is true **for you**: if you rebuilt the project yourself with the learning guide, say so; describe the reference
> implementation honestly otherwise. Never claim users, production traffic or results you don't have.

## LinkedIn post (EN)

🚀 **StageFlow — Your talent. Your future. Your flow.**

Finding an internship in Morocco often means juggling LinkedIn posts, WhatsApp groups and e-mails — and never knowing where your applications stand.
For my software engineering & AI curriculum I designed and built **StageFlow**, a full-stack internship platform:

🎓 **Students** get a career workspace: an explainable **Smart Match** score for every offer (skills, field, level, location, type, availability — every point justified), a tracker with list / kanban / timeline views, an interview hub, and a skill-gap analysis with project ideas.
🏢 **Companies** get a recruitment studio: multi-step offer editor with a controlled lifecycle, a **drag-and-drop pipeline** validated by the server (with optimistic UI and rollback), interview scheduling and recruitment analytics.
🛡️ **Admins** moderate accounts, companies, offers and reports, with an audit log.

Under the hood:
• Angular 22 (standalone, Signals, zoneless), Angular CDK, ECharts, a custom design system with dark mode and a Ctrl+K command palette
• Spring Boot 4.2 on Java 25, Spring Security (JWT in HttpOnly cookies, rotating refresh tokens, CSRF), JPA/Hibernate, Flyway
• MySQL 8.4 with constraints that back up every business rule
• Tests: 95 backend (JUnit/Mockito + Testcontainers MySQL), 35 frontend (Vitest), 28 E2E (Playwright + axe) — Docker Compose & GitHub Actions

A design choice I'm proud of: the match score is **transparent rules, not a black box**, it never uses sensitive attributes, and it never rejects anyone automatically.

v1.1 ("production ready"): e-mail verification & password reset, recruiting teams, real-time notifications (Server-Sent Events), English/French/Arabic with RTL,
WCAG 2.2 AA fixes checked with axe, a hardened Docker setup with HTTPS, and Smart Match 2.0 — it reads the CV **locally** (PDFBox + TF-IDF, no external AI)
and shows the terms a profile shares with each offer, while recruiters keep the rules-only score. I deliberately publish **no accuracy number**: there is no real outcome data yet.

Code & docs (architecture, UML, ADRs): <your GitHub link>
#Angular #SpringBoot #Java #MySQL #FullStack #SoftwareEngineering #Portfolio

## Post LinkedIn (FR)

🚀 **StageFlow — Your talent. Your future. Your flow.**
Dans le cadre de mon cycle ingénieur (génie logiciel & IA), j'ai conçu et développé StageFlow, une plateforme full stack de gestion des offres de stage
et de suivi des candidatures : score de compatibilité **explicable**, suivi des candidatures en Kanban et timeline, pipeline recruteur en drag & drop validé
côté serveur, entretiens, messagerie, statistiques et back-office de modération.
Stack : Angular 22 · Spring Boot 4.2 / Java 25 · MySQL 8.4 · Spring Security (JWT en cookies HttpOnly + CSRF) · Flyway · Testcontainers · Playwright · Docker · GitHub Actions.
Lien : <votre lien GitHub>

## CV line (EN)
**StageFlow — Internship & application-tracking platform** (Angular 22, Spring Boot 4.2/Java 25, MySQL 8.4) — Designed and developed a full-stack SaaS with 3 role-based
workspaces; implemented cookie-based JWT auth with refresh-token rotation and CSRF protection, a server-validated drag-and-drop recruitment pipeline,
an explainable rule-based matching engine (unit-tested), Flyway-managed schema, and Testcontainers/Playwright test suites; containerised with Docker Compose and CI on GitHub Actions.

## Ligne CV (FR)
**StageFlow — Plateforme de gestion des stages et des candidatures** (Angular 22, Spring Boot 4.2, MySQL 8.4) — Conception et développement d'une application full stack
à 3 espaces (étudiant, recruteur, admin) : authentification JWT en cookies HttpOnly avec rotation des refresh tokens et CSRF, pipeline de recrutement drag & drop
validé côté serveur, moteur de matching explicable testé unitairement, migrations Flyway, tests Testcontainers et Playwright, Docker Compose et CI GitHub Actions.

## 90-second demo video script
1. (0–10 s) Landing: slogan, live stats, search "angular".
2. (10–30 s) Log in as Amina → dashboard → open an offer → Smart Match explanation → apply in 4 steps → timeline.
3. (30–60 s) Log in as Sofia → pipeline → drag Mehdi to *Under review* → try an illegal move (refused) → open Amina's drawer → schedule an interview.
4. (60–75 s) Back as Amina → notification → confirm interview in the calendar → Career insights (dark mode).
5. (75–90 s) Admin overview → audit log → Swagger UI → "built with Angular 22, Spring Boot 4.2, MySQL 8.4 — link in description".

## Interview questions to prepare (answers in docs/LEARNING_GUIDE.md)
Why DTOs? · 401/403/404 · duplicate applications under concurrency · why HttpOnly cookies + CSRF · refresh token rotation · N+1 · `open-in-view=false` ·
why a modular monolith · why Flyway · how the Kanban rollback works · why the matching is not "AI" and how you'd evaluate a v2 · Signals vs Observables ·
how two tabs refreshing at once were logging users out (and the fix) · why SSE and not WebSocket · what a transactional outbox is · TF-IDF in two sentences ·
why recruiters don't see the text-based score.
