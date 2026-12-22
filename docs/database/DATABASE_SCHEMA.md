# StageFlow — Database (MySQL 8.4 LTS)

The schema is **owned by Flyway** (`backend/src/main/resources/db/migration`). Hibernate only *validates* it
(`spring.jpa.hibernate.ddl-auto=validate`) — it never creates or alters tables.

| Migration | Content |
|---|---|
| `V1__init_schema.sql` | 19 tables, PK/FK/UNIQUE/CHECK constraints, indexes |
| `V2__reference_data.sql` | Real reference data: 10 categories, 81 skills (not demo data) |
| `V3__security_hardening.sql` (1.1.0) | `refresh_tokens.revoke_reason`; `login_throttle`; `users.email_verified_at` (existing accounts back-filled as verified); `user_tokens` |
| `V4__email_outbox_and_preferences.sql` (1.1.0) | `email_outbox` (transactional outbox), `notification_preferences`, `interviews.reminder_sent_at` + index |
| `V5__company_invitations.sql` (1.1.0) | `company_invitations` |
| `V7__user_sessions.sql` (1.2.0) | `user_sessions` (sid = refresh family id), widened `revoke_reason` CHECK, backfill of live 1.1.0 families |
| `V8__privacy_lifecycle_and_outbox_lease.sql` (1.2.0) | `users.deletion_requested_at/deletion_scheduled_at/anonymized_at`, `email_outbox.claimed_until`, `ACCOUNT_DELETED` reason |
| `V6__smart_match_v2.sql` (1.1.0) | `resumes.extracted_text`, `resumes.text_status`; `skill_aliases` (124 synonyms seeded by skill **name**) |

> **Compatibility rule:** applied migrations are never edited (Flyway checksums would fail). V3–V6 are **additive** (new tables/columns, back-fills); no column is
> dropped or renamed. Verified on 27 Nov 2026 by starting 1.1.0 on a database created and seeded by the 1.0.0 code: V3→V6 applied, every row count unchanged,
> existing users can log in (not blocked by e-mail verification), their applications are intact, old resumes get their text extracted by the backfill job.

> **Why Flyway rather than `ddl-auto=update`?** `update` guesses changes, never drops/renames safely, and leaves no history.
> Migrations are versioned SQL files reviewed in Git, replayed identically on every machine (dev, CI with Testcontainers, prod).
> In production you **never** let the ORM modify the schema.

## Entity-relationship diagram

```mermaid
erDiagram
  users ||--o{ refresh_tokens : has
  users ||--o| student_profiles : "is (student)"
  users ||--o| company_members : "is (recruiter)"
  companies ||--|{ company_members : employs
  categories ||--o{ student_profiles : "domain of"
  student_profiles ||--o{ student_skills : has
  skills ||--o{ student_skills : "rated in"
  student_profiles ||--o{ resumes : uploads
  companies ||--o{ internship_offers : publishes
  users ||--o{ internship_offers : "created by"
  categories ||--o{ internship_offers : classifies
  internship_offers ||--o{ offer_skills : requires
  skills ||--o{ offer_skills : "required in"
  internship_offers ||--o{ applications : receives
  student_profiles ||--o{ applications : submits
  applications ||--|{ application_status_history : "tracked by"
  applications ||--o{ application_notes : "annotated by"
  applications ||--o{ interviews : schedules
  applications ||--o| conversations : "discussed in"
  conversations ||--o{ messages : contains
  student_profiles ||--o{ favorites : saves
  internship_offers ||--o{ favorites : "saved as"
  users ||--o{ notifications : receives
  internship_offers ||--o{ reports : "flagged by"
  users ||--o{ audit_logs : performs
  users ||--o{ user_tokens : "verify / reset"
  users ||--o| notification_preferences : configures
  users ||--o{ email_outbox : "e-mailed"
  companies ||--o{ company_invitations : invites
  skills ||--o{ skill_aliases : "also written as"
  login_throttle {
    char64 throttle_key PK
  }
```

## Data dictionary (main tables)

| Table | Why it exists | Key columns & constraints |
|---|---|---|
| `users` | One login for every role | `email` **UNIQUE**; `role` CHECK in (STUDENT, RECRUITER, ADMIN); `status` CHECK (ACTIVE, SUSPENDED); `password_hash` = BCrypt |
| `refresh_tokens` | Server-side sessions that can be revoked | `token_hash` UNIQUE (SHA-256, raw token never stored); `family_id` groups rotations for reuse detection |
| `categories`, `skills` | Shared catalog (normalised, avoids "Angular" vs "angular") | `name` and `slug` UNIQUE; `skills.family` CHECK |
| `companies` | Employer page | `slug` UNIQUE (public URL); `verified` flag set by admins |
| `company_members` | N recruiters per company | `user_id` **UNIQUE** ⇒ a recruiter belongs to one company |
| `student_profiles` | Student data separated from auth data (1-1 with users) | `user_id` UNIQUE; FK `domain_category_id` ON DELETE SET NULL |
| `student_skills` | Association **with data** (level) | UNIQUE(`student_profile_id`, `skill_id`); `level` CHECK 1..5 |
| `resumes` | Uploaded PDFs (metadata + extracted text) | `storage_key` UUID UNIQUE — files live outside the DB, outside public folders; `extracted_text` MEDIUMTEXT + `text_status` CHECK (V6) |
| `internship_offers` | Offers + lifecycle | `status` CHECK; `duration_months` CHECK 1..12; `stipend_mad` ≥ 0; indexes on (status, deadline), (company_id, status), city |
| `offer_skills` | Association with data (`required`) | UNIQUE(`offer_id`, `skill_id`) |
| `applications` | The core entity | **UNIQUE(`offer_id`, `student_profile_id`)** ⇒ no duplicate application (BR-APP-01) even under a race condition; resume snapshot columns; `match_score` CHECK 0..100 |
| `application_status_history` | Append-only audit of each status change | powers the timeline and the funnel analytics |
| `application_notes` | Internal recruiter notes | never exposed to students |
| `interviews` | Interview planning | `mode` / `status` CHECK; `duration_minutes` 10..480 |
| `favorites` | Saved offers | UNIQUE(student, offer) |
| `notifications` | Persistent notification center | index (recipient_id, read_at, created_at) for the unread counter |
| `conversations`, `messages` | Messaging scoped to an application | `conversations.application_id` UNIQUE |
| `reports` | Moderation flags | `reason` / `status` CHECK |
| `audit_logs` | Security & admin trail | `actor_id` ON DELETE SET NULL (keep history if a user is deleted) |
| `user_tokens` (V3) | E-mail verification & password reset links | `token_hash` UNIQUE (SHA-256); `purpose` CHECK; `used_at` set atomically (single use); index (user_id, purpose, created_at) for rate limits |
| `login_throttle` (V3) | Brute-force counters shared by all instances | PK `throttle_key` = SHA-256("email\|ip") or SHA-256("email") — no raw personal data; upsert `INSERT … ON DUPLICATE KEY UPDATE` |
| `email_outbox` (V4) | E-mails written in the business transaction, sent later | `dedup_key` UNIQUE (idempotent jobs); `status` CHECK; index (status, next_attempt_at) for the dispatcher |
| `notification_preferences` (V4) | Opt-in/out per e-mail category | PK = user_id (absent row = defaults) |
| `company_invitations` (V5) | Team invitations by e-mail | `token_hash` UNIQUE; `member_role` CHECK; `accepted_at` / `revoked_at` |
| `skill_aliases` (V6) | Synonyms for Smart Match 2.0 ("k8s" → Kubernetes) | `alias` UNIQUE (one meaning per alias), FK ON DELETE CASCADE |

## Query plans (EXPLAIN, MySQL 8.4, demo dataset)
Run in MySQL Workbench on the demo database (27 Nov 2026). Small tables: the optimizer's choices can change with volume, so re-check on real data.

| Query (code) | Plan | Comment |
|---|---|---|
| Due e-mails `WHERE status='PENDING' AND next_attempt_at <= now ORDER BY next_attempt_at LIMIT 20` (`OutboxEmailRepository.findDueIds`) | `range` on `ix_email_outbox_due`, **Using index** | covering index: the dispatcher never scans sent e-mails |
| Interview reminders `status IN (…) AND scheduled_at BETWEEN now AND now+24h AND reminder_sent_at IS NULL` | `range` on `ix_interviews_scheduled` (candidate: `ix_interviews_status_scheduled`) | both indexes usable; optimizer picks the more selective on this data |
| Refresh token by hash `… FOR UPDATE` | `const` on UNIQUE `token_hash` | one row locked, never a range lock |
| Login throttle by key | `const` on PK | one row per key |
| Latest CV text `WHERE student_profile_id = ? AND text_status='EXTRACTED' ORDER BY uploaded_at DESC LIMIT 1` | `ref` on `fk_resumes_profile`, filesort | ≤ 5 rows per student (business rule): an extra index would not pay off |
| Evaluation `applications JOIN application_status_history GROUP BY application` | `ALL` on applications + `ref` on `ix_history_application` | admin-only, on demand; full scan acceptable up to ~10⁵ applications, then pre-aggregate |

N+1 checks: lists use `@EntityGraph`/join fetch (offers with company and skills, pipeline cards, recruiter interviews); admin statistics use aggregate
queries (`COUNT … GROUP BY`) since 1.1.0 instead of loading entities.

## Normalisation

- **1NF:** atomic columns (skills are rows in `student_skills`, not a comma list). The only exception is
  `student_profiles.preferred_cities` — a small display list that is never joined or filtered in SQL (documented trade-off).
- **2NF/3NF:** company data lives in `companies`, never repeated in `internship_offers`; skill names live in `skills`.
- **Deliberate denormalisation:** `applications.resume_original_filename / resume_storage_key / match_score` are a *snapshot*
  of what was sent — historical truth, not a duplicate.

## Deletion & archiving strategy

- Business entities are **archived, not deleted** (offers → `ARCHIVED`, accounts → `SUSPENDED`), so history and statistics stay consistent.
- `ON DELETE CASCADE` only for pure children (skills of a profile, history of an application, messages of a conversation).
- `ON DELETE SET NULL` where history must survive (audit actor, history `changed_by`).

## Dates & time zones

All instants are stored as `DATETIME(6)` in **UTC** (`hibernate.jdbc.time_zone=UTC`, Java `Instant`). Calendar-only values
(deadline, availability) are `DATE` ↔ `LocalDate`. The browser converts to the user's local time for display.

## JPA mapping cheat-sheet

| SQL | JPA |
|---|---|
| FK `company_id` on `internship_offers` | `@ManyToOne(fetch = LAZY) @JoinColumn(name = "company_id")` |
| `student_skills` with `level` | entity `StudentSkill` + `@OneToMany(mappedBy = "profile", cascade = ALL, orphanRemoval = true)` |
| `user_id UNIQUE` | `@OneToOne @JoinColumn(unique = true)` |
| VARCHAR + CHECK | `@Enumerated(EnumType.STRING)` (never `ORDINAL`: reordering an enum would corrupt data) |
| N+1 avoidance | `@EntityGraph(attributePaths = {...})` on repository methods + `default_batch_fetch_size: 50` |

## Useful queries (MySQL Workbench)

```sql
-- Funnel for one company
SELECT h.to_status, COUNT(DISTINCT h.application_id)
FROM application_status_history h
JOIN applications a ON a.id = h.application_id
JOIN internship_offers o ON o.id = a.offer_id
WHERE o.company_id = 2
GROUP BY h.to_status;

-- Prove the duplicate rule is enforced by MySQL itself (expect ERROR 1062)
INSERT INTO applications (offer_id, student_profile_id, status, submitted_at, updated_at)
SELECT offer_id, student_profile_id, 'SUBMITTED', NOW(6), NOW(6) FROM applications LIMIT 1;
```
