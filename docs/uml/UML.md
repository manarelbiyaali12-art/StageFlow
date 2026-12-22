# StageFlow — UML models

All diagrams are written in **Mermaid** (rendered natively by GitHub). Each section starts with *why* the diagram exists and *how* it was derived — the reasoning matters more than the picture.

---

## 1. Use case diagram (global)

**Why:** list *who* uses the system and *what goal* each one achieves — before thinking about screens or code.
**How we found the actors:** "who interacts with StageFlow from outside?" → Visitor, Student, Recruiter, Administrator (+ the System clock for expirations and reminders).
**How we found the use cases:** one use case = one goal that brings value to an actor ("Apply to an offer", not "click a button").

```mermaid
flowchart LR
  V([Visitor]) --- UC1((Browse & search offers))
  V --- UC2((View company page))
  V --- UC3((Register · verify e-mail · Log in · reset password))
  S([Student]) --- UC4((Manage career profile & resumes))
  S --- UC5((See Smart Match explanation))
  S --- UC6((Apply to an offer))
  S --- UC7((Track & withdraw applications))
  S --- UC8((Confirm / reschedule interview))
  S --- UC9((Save offers))
  S --- UC10((Career insights / skill gap))
  S --- UC11((Message recruiter))
  S --- UC25((Upload CV & get text-based match 2.0))
  S --- UC26((Choose language & e-mail preferences))
  R([Recruiter]) --- UC12((Manage company profile))
  R --- UC13((Create & publish offers))
  R --- UC14((Move candidates in pipeline))
  R --- UC15((Schedule interviews))
  R --- UC16((Internal notes))
  R --- UC17((Recruitment analytics))
  R --- UC27((Invite & manage team — owner))
  R --- UC28((Accept a team invitation))
  R --- UC11
  A([Administrator]) --- UC18((Suspend / reactivate accounts))
  A --- UC19((Verify companies))
  A --- UC20((Moderate offers & reports))
  A --- UC21((Manage catalog))
  A --- UC22((Read audit log))
  A --- UC29((Read Smart Match evaluation))
  C([System clock]) --- UC23((Expire overdue offers))
  C --- UC24((Remind expiring favorites))
  C --- UC30((Send interview reminders · weekly digest · retry e-mails))
  S -.inherits.-> V
  R -.inherits.-> V
```

`UC6 Apply` **includes** "check offer is open" and "snapshot resume". `UC14 Move candidate` is **extended** by `UC15 Schedule interview` when the target column is *Interview*.

### Detailed use case — UC6 "Apply to an offer"

| Item | Content |
|---|---|
| Actor | Student (authenticated) |
| Pre-conditions | Offer is PUBLISHED and deadline ≥ today; the student has not applied yet |
| Main flow | 1. Student opens the offer. 2. Clicks *Apply now*. 3. Sees profile completeness. 4. Picks a resume (or uploads one). 5. Writes an optional cover letter. 6. Reviews and submits. 7. System saves the application, its first history entry, a resume snapshot, the match score, and notifies the company's recruiters. 8. Student is redirected to the timeline. |
| Alternative flows | 4a. No resume → apply without resume. 7a. Already applied → **409 Conflict**. 7b. Offer closed meanwhile → **422**. 7c. Session expired → silent refresh, then retry. |
| Post-condition | Application in status SUBMITTED, visible to both sides |

---

## 2. Class diagram (domain model)

**How we found the classes:** nouns of the requirements that carry data and a lifecycle (User, Company, InternshipOffer, Application, Interview…). Verbs became methods (`transitionTo`, `isOpenForApplications`).
**Associations & cardinalities:** read each rule as a sentence in both directions — "a company *has* 1..* recruiters; a recruiter *belongs to* exactly 1 company".
**Association classes:** `StudentSkill` and `OfferSkill` exist because the link itself carries data (`level`, `required`) — a plain `@ManyToMany` could not store it.
**Composition vs aggregation:** an `Application` *owns* its `ApplicationStatusHistory` (composition: delete the application ⇒ history goes too). An `InternshipOffer` *references* `Skill`s from a shared catalog (aggregation: deleting an offer never deletes a skill).
**Why no inheritance for Student/Recruiter?** Roles are a fixed enum on `User`, and role-specific data lives in separate 1-1 tables (`StudentProfile`, `CompanyMember`). This avoids JPA inheritance complexity and lets the same login logic serve every role.

```mermaid
classDiagram
  direction LR
  class User { +Long id; +String email; +String passwordHash; +String fullName; +Role role; +UserStatus status; +isActive() bool }
  class Role { <<enumeration>> STUDENT RECRUITER ADMIN }
  class RefreshToken { +String tokenHash; +String familyId; +Instant expiresAt; +Instant revokedAt; +isUsable(now) bool; +revoke() }
  class Company { +String name; +String slug; +String sector; +boolean verified; +verify() }
  class CompanyMember { +MemberRole memberRole; +String jobTitle }
  class StudentProfile { +String headline; +StudyLevel studyLevel; +String city; +LocalDate availableFrom; +String preferredWorkMode; +String preferredType; +preferredCityList() }
  class StudentSkill { +int level }
  class Resume { +String label; +String storageKey; +long sizeBytes }
  class Skill { +String name; +SkillFamily family }
  class Category { +String name; +String slug }
  class InternshipOffer { +String title; +WorkMode workMode; +InternshipType type; +RequiredLevel level; +LocalDate deadline; +OfferStatus status; +isOpenForApplications(today) bool; +transitionTo(target, today) }
  class OfferSkill { +boolean required }
  class Application { +ApplicationStatus status; +String coverLetter; +String resumeStorageKey; +Integer matchScore; +transitionTo(target, actor) ApplicationStatus }
  class ApplicationStatusHistory { +ApplicationStatus from; +ApplicationStatus to; +String note; +Instant changedAt }
  class ApplicationNote { +String body }
  class Interview { +Instant scheduledAt; +int durationMinutes; +InterviewMode mode; +InterviewStatus status; +requireActive() }
  class Favorite
  class Conversation { +Instant lastMessageAt }
  class Message { +String body; +Instant sentAt }
  class Notification { +NotificationType type; +String title; +Instant readAt; +markRead() }
  class Report { +Reason reason; +String status; +resolve() }
  class AuditLog { +String action; +String targetType; +Long targetId }

  User "1" -- "0..*" RefreshToken
  User "1" -- "0..1" StudentProfile
  User "1" -- "0..1" CompanyMember
  Company "1" *-- "1..*" CompanyMember
  StudentProfile "1" *-- "0..*" StudentSkill
  Skill "1" -- "0..*" StudentSkill
  StudentProfile "1" *-- "0..5" Resume
  StudentProfile "0..*" --> "0..1" Category : domain
  Company "1" -- "0..*" InternshipOffer
  InternshipOffer "1" *-- "0..*" OfferSkill
  Skill "1" -- "0..*" OfferSkill
  InternshipOffer "0..*" --> "0..1" Category
  InternshipOffer "1" -- "0..*" Application
  StudentProfile "1" -- "0..*" Application
  Application "1" *-- "1..*" ApplicationStatusHistory
  Application "1" *-- "0..*" ApplicationNote
  Application "1" *-- "0..*" Interview
  Application "1" -- "0..1" Conversation
  Conversation "1" *-- "0..*" Message
  StudentProfile "1" -- "0..*" Favorite
  InternshipOffer "1" -- "0..*" Favorite
  User "1" -- "0..*" Notification
  InternshipOffer "1" -- "0..*" Report
```

**From UML to Java:** each class → an `@Entity`; each `1..*` association → `@ManyToOne` on the "many" side + optional `@OneToMany(mappedBy=…)` on the "one" side; composition → `cascade = ALL, orphanRemoval = true`; enumerations → `@Enumerated(EnumType.STRING)`.

---

## 3. Sequence diagrams

### 3.1 Apply to an offer (the full stack, end to end)

```mermaid
sequenceDiagram
  actor S as Student
  participant UI as ApplyDialogComponent
  participant API as StudentApi (HttpClient)
  participant I as authInterceptor
  participant SEC as Spring Security filter chain
  participant C as ApplicationController
  participant SVC as StudentApplicationService
  participant ME as MatchingEngine
  participant FS as FileStorageService
  participant DB as MySQL

  S->>UI: Submit application
  UI->>API: apply(offerId, resumeId, coverLetter)
  API->>I: POST /api/v1/internships/{id}/applications (+X-XSRF-TOKEN)
  I->>SEC: request with sf_at cookie
  SEC->>SEC: CSRF check, decode JWT, load user (ACTIVE?), role STUDENT?
  SEC->>C: authenticated request
  C->>C: JSON → ApplyRequest, @Valid
  C->>SVC: apply(userId, offerId, req)
  SVC->>DB: SELECT offer (+company) / exists application?
  alt offer closed
    SVC-->>C: BusinessRuleException → 422
  else already applied
    SVC-->>C: ConflictException → 409
  else ok
    SVC->>FS: copy(resume) → snapshot key
    SVC->>ME: match(profile, offer, today)
    SVC->>DB: INSERT application, INSERT history, INSERT notifications (one transaction)
    SVC-->>C: StudentApplicationDetail (DTO)
    C-->>API: 201 Created + JSON
  end
  API-->>UI: Observable emits
  UI-->>S: toast + redirect to timeline
```

### 3.2 Kanban drag & drop with optimistic UI and rollback

```mermaid
sequenceDiagram
  actor R as Recruiter
  participant K as PipelineComponent
  participant API as RecruiterApi
  participant SVC as RecruiterApplicationService
  participant DB as MySQL
  R->>K: drop card on "Shortlisted"
  K->>K: allowedTargets contains target? (else toast + flash)
  K->>K: decision? (Accept/Reject → confirm dialog)
  K->>K: optimistic move (signal update)
  K->>API: PATCH /recruiter/applications/{id}/status
  API->>SVC: changeStatus(...)
  SVC->>SVC: owned by recruiter's company? (else 404)
  SVC->>SVC: Application.transitionTo(target, RECRUITER) (else 422)
  SVC->>DB: UPDATE application, INSERT history, INSERT notification, INSERT audit
  alt success
    API-->>K: 200 PipelineCard
  else error
    API-->>K: 4xx Problem Details
    K->>K: restore previous card (rollback) + toast
  end
```

### 3.3 Silent session refresh — 1.1.0 (locked rotation, grace window, shared refresh)

```mermaid
sequenceDiagram
  participant UI as Angular (2 parallel requests)
  participant I as authInterceptor
  participant ST as AuthStore
  participant API as AuthService
  participant DB as MySQL
  UI->>API: GET /me/dashboard + GET /notifications (expired sf_at)
  API-->>I: 401, 401
  I->>ST: refresh() — both 401s share ONE request (shareReplay)
  ST->>API: POST /auth/refresh (sf_rt, path /api/v1/auth)
  API->>DB: SELECT … FROM refresh_tokens WHERE token_hash=? FOR UPDATE
  alt active token
    API->>DB: UPDATE … SET revoked_at, revoke_reason='ROTATED' WHERE id=? AND revoked_at IS NULL
    API->>DB: INSERT new token (same family)
    API-->>ST: 200 Me + new cookies
    I->>API: replay both requests → 200
  else revoked as ROTATED less than 5 s ago (another tab won the race) — 1.2.0
    API-->>ST: 200 + a fresh ACCESS token only (no new refresh cookie; the winner's cookie stays)
  else older reuse = replay
    API->>DB: revoke the whole session + its refresh family (REUSE_DETECTED) + audit
    API-->>ST: 401
    ST->>ST: handleSessionLost(): user=null, sessionExpired=true
    ST-->>UI: on a protected page → /login?expired=1&returnUrl=… (public page: stay)
  end
```

### 3.4 Registration with e-mail verification

```mermaid
sequenceDiagram
  actor S as Student
  participant UI as Angular
  participant A as AuthService
  participant DB as MySQL
  participant D as EmailDispatcher
  participant M as Mailpit / SMTP
  S->>UI: register form (strong password, terms)
  UI->>A: POST /auth/register
  A->>DB: INSERT user (email_verified_at NULL) + user_tokens(hash, 24 h) + email_outbox — one transaction
  A-->>UI: 201 {verificationRequired:true} → /check-email (resend after 60 s)
  D->>DB: due e-mails
  D->>M: "Confirm your StageFlow e-mail address" (link with raw token)
  S->>UI: clicks the link → /verify-email?token=…
  UI->>A: POST /auth/verify-email
  A->>DB: UPDATE user_tokens SET used_at=now WHERE hash=? AND used_at IS NULL AND expires_at>now (atomic, single use)
  A->>DB: users.email_verified_at = now
  A-->>UI: 200 Me + session cookies → onboarding
```

### 3.5 Real-time notification (SSE, after commit)

```mermaid
sequenceDiagram
  participant R as Recruiter UI
  participant S as RecruiterApplicationService
  participant L as RealtimeListener
  participant H as SseHub
  participant B as Student browser (EventSource /api/v1/stream)
  B->>H: GET /api/v1/stream (cookie auth) → event: ready
  R->>S: PATCH /recruiter/applications/42/status SHORTLISTED
  S->>S: transition + history + notification + outbox e-mail (1 transaction)
  S-->>L: NotificationCreated (published in the transaction)
  Note over L: @TransactionalEventListener(AFTER_COMMIT): nothing is pushed if the transaction rolls back
  L->>H: sendToUser(student, "notification"), "unread-count"
  H-->>B: event: notification / event: unread-count → bell badge updates without reload
  Note over B: connection lost → exponential backoff reconnect, 60 s polling fallback meanwhile
```

### 3.6 Smart Match 2.0 for one offer

```mermaid
sequenceDiagram
  participant UI as Offer page
  participant MS as MatchingService
  participant OC as OfferCorpus (cache 5 min)
  participant SA as SemanticAnalyzer
  participant E as MatchingEngine (v1, unchanged)
  participant HM as HybridMatcher
  UI->>MS: GET /me/matches/12
  MS->>OC: snapshot() (TF-IDF model + open-offer vectors)
  MS->>SA: studentText(profile): headline + bio + skills + latest CV text, minus own name
  MS->>SA: analyze(student, [offer 12]) → cosine, percentile among open offers, shared terms, CV skills not in profile
  MS->>E: match(profile, offer, today) → 6 criteria, 100 points
  MS->>HM: combine(rules, percentile, insight) → rules × 0.8 + 20 × percentile
  HM-->>UI: score + 7 criteria + explanations (recruiters receive the rules result only)
```

## 4. Activity diagram — application process (student side)

```mermaid
flowchart TD
  A([Open offer]) --> B{Logged in as student?}
  B -- no --> L[Log in / register] --> A
  B -- yes --> C{Already applied?}
  C -- yes --> T[Show status + link to timeline]
  C -- no --> D{Offer open?}
  D -- no --> X[Show 'no longer accepting applications']
  D -- yes --> E[Step 1: profile completeness]
  E --> F[Step 2: choose / upload PDF resume]
  F --> G[Step 3: cover letter]
  G --> H[Step 4: review]
  H --> I[Submit]
  I --> J{Server response}
  J -- 201 --> K([Timeline page + notification to recruiters])
  J -- 409/422 --> M[Error toast, dialog stays open]
```

---

## 5. State diagrams

### 5.1 Application

```mermaid
stateDiagram-v2
  [*] --> SUBMITTED : student applies
  SUBMITTED --> UNDER_REVIEW : recruiter
  SUBMITTED --> SHORTLISTED : recruiter
  SUBMITTED --> REJECTED : recruiter
  UNDER_REVIEW --> SHORTLISTED : recruiter
  UNDER_REVIEW --> REJECTED : recruiter
  SHORTLISTED --> UNDER_REVIEW : recruiter
  SHORTLISTED --> INTERVIEW_SCHEDULED : interview scheduled (system)
  SHORTLISTED --> ACCEPTED : recruiter
  SHORTLISTED --> REJECTED : recruiter
  INTERVIEW_SCHEDULED --> SHORTLISTED : last interview cancelled (system) / recruiter
  INTERVIEW_SCHEDULED --> ACCEPTED : recruiter
  INTERVIEW_SCHEDULED --> REJECTED : recruiter
  SUBMITTED --> WITHDRAWN : student
  UNDER_REVIEW --> WITHDRAWN : student
  SHORTLISTED --> WITHDRAWN : student
  INTERVIEW_SCHEDULED --> WITHDRAWN : student
  ACCEPTED --> [*]
  REJECTED --> [*]
  WITHDRAWN --> [*]
```

Implemented in `ApplicationStatus.allowedTargets()` + `canTransitionTo(target, actor)` and unit-tested in `ApplicationStatusTest`.

### 5.2 Internship offer

```mermaid
stateDiagram-v2
  [*] --> DRAFT
  DRAFT --> PUBLISHED : publish (deadline ≥ today)
  DRAFT --> ARCHIVED
  PUBLISHED --> PAUSED
  PUBLISHED --> CLOSED
  PUBLISHED --> EXPIRED : deadline passed (scheduled job)
  PAUSED --> PUBLISHED
  PAUSED --> CLOSED
  PAUSED --> EXPIRED : deadline passed
  EXPIRED --> PUBLISHED : new deadline
  EXPIRED --> ARCHIVED
  CLOSED --> ARCHIVED
  ARCHIVED --> [*]
```

---

## 6. Component diagram (1.1.0)

```mermaid
flowchart TB
  subgraph Browser["Browser — Angular 22 SPA (zoneless, signals)"]
    direction TB
    Pages[Feature pages<br/>public · auth · student · recruiter · admin · settings] --> Stores[AuthStore · NotificationsStore · RealtimeService · API services]
    Stores --> HC[HttpClient + csrfInterceptor + authInterceptor]
    Stores --> ES[EventSource /api/v1/stream]
    I18N[i18n: en/fr/ar typed dictionaries · RTL] --- Pages
    Shared[Design system: match panel · charts · timeline · kanban · calendar] --- Pages
  end
  subgraph API["Spring Boot 4.2 — modular monolith"]
    direction TB
    SEC[security: API chain :8080 · management chain :9091 · JWT · CSRF · throttle] --> CTRL[Controllers /api/v1]
    CTRL --> MOD[auth · student · company/team · internship · application · interview · messaging · notification · favorite · analytics · admin]
    CTRL --> MATCH[matching: rules v1 · text/TF-IDF · hybrid · evaluation]
    MOD --> MAIL[mail: outbox · dispatcher · templates · preferences]
    MOD --> RT[realtime: SseHub · AFTER_COMMIT listener]
    MOD --> REPO[Spring Data JPA repositories]
    MATCH --> REPO
    MOD --> FS[FileStorageService · PDFBox extractor]
  end
  HC -- "HTTPS · JSON · cookies" --> SEC
  ES -- "text/event-stream" --> RT
  REPO -- "JDBC / Hibernate" --> DB[(MySQL 8.4<br/>Flyway V1–V6)]
  MAIL -- SMTP --> SMTP[(Mailpit dev / provider prod)]
  FS --> Disk[(Private file volume)]
```

## 7. Deployment diagram (production compose)

```mermaid
flowchart LR
  U[User browser] -- "HTTPS 443 (HTTP 80 → 308)" --> RP[caddy:2.10<br/>Let's Encrypt · HSTS · zstd/gzip]
  subgraph host["Docker host — docker-compose.prod.yml"]
    RP -- "web network" --> N[frontend<br/>nginx-unprivileged 1.30 · uid 101 · read-only<br/>SPA + /api proxy + CSP + SSE no-buffering]
    N -- ":8080" --> B[backend<br/>Spring Boot · JRE 25 · uid 10001 · read-only<br/>profile prod + ProductionGuard]
    B -- "data network (internal)" --> M[(mysql:8.4<br/>volume mysql-data)]
    B --> V[(volume uploads)]
    B -- "egress network" --> S[(SMTP provider)]
    P[prometheus v3.8<br/>profile monitoring] -- ":9091 internal" --> B
    G[grafana 12.4<br/>127.0.0.1:3000] --> P
  end
  BK[scripts/backup.sh<br/>cron 02:15] -. mysqldump + uploads .-> M
```

## 8. Front-end / back-end architecture at a glance

| Concern | Frontend (Angular) | Backend (Spring Boot) |
|---|---|---|
| Entry | `main.ts` → `applyDocumentLanguage()` → `bootstrapApplication` | `StageFlowApplication` |
| Routing / endpoints | `app.routes.ts` (lazy pages, `roleGuard`, `authGuard`, `guestGuard`) | `@RestController` per module under `/api/v1` |
| Security | UX only: guards, interceptors, `sessionExpired` notice | Real enforcement: filter chains, roles, ownership checks |
| State | signals in stores; `loadState()` per page | database (single source of truth) + per-instance caches (skill dictionary, offer corpus) |
| Errors | `ErrorStateComponent` + toasts; Problem Details `code` mapped to messages | `GlobalExceptionHandler` → RFC 9457 |
| Real time | `RealtimeService` (EventSource, backoff, polling fallback) | `SseHub`, `RealtimeListener` |
| i18n | typed dictionaries, `t`/`td` pipes, `LOCALE_ID`, RTL | English messages; codes for the UI to translate |
