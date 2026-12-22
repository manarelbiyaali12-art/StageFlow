# Privacy — how StageFlow handles personal data

> Inspired by GDPR principles (minimisation, purpose limitation, storage limitation, access, erasure). **This is engineering documentation, not legal advice,
> and StageFlow is not certified or declared "GDPR compliant"**: that needs a legal review of the real deployment (controller identity, legal basis,
> processors, retention decisions, DPA with the hosting provider).

## 1. What is stored, why, and for how long
| Data | Where | Purpose | Retention (configurable: `stageflow.privacy.*`) |
|---|---|---|---|
| E-mail, name, password hash, role | `users` | account | until anonymisation |
| Profile (headline, bio, university, city, links…) | `student_profiles`, `student_skills` | profile & matching | until anonymisation |
| CV files + extracted text | storage dir, `resumes.extracted_text` | applications & Smart Match | until the student deletes the CV or the account is anonymised |
| CV snapshot sent with an application | storage dir, `applications.resume_storage_key` | the recruiter's record | until anonymisation of the applicant |
| Cover letters, messages | `applications`, `messages` | recruiting conversation | letters/messages text erased at anonymisation |
| Notifications | `notifications` | in-app feed | read: 90 days; any: 365 days |
| Sessions | `user_sessions` (coarse device label, dates) | security, "my devices" | revoked rows 30 days; idle ones after the refresh-token lifetime |
| Audit log (ids, action names, no content) | `audit_logs` | security forensics | 365 days |
| Outbox e-mails | `email_outbox` | reliable delivery | body erased **as soon as sent**; row deleted after 30 days (failed: body erased after 7 days, row deleted after 90) |
| Login throttle | `login_throttle` | brute-force protection | short window |

**Not collected:** IP addresses are never stored (they are used in memory for rate limiting only); raw User-Agent strings are never stored (only a label like "Chrome · Windows");
no third-party trackers; fonts are self-hosted (no request to Google).

## 2. Rights implemented in the app (Settings → Security)
* **Export** — `GET /api/v1/account/data-export`: JSON with account, profile, skills, CV metadata, applications, interviews, favourites, messages *you sent*, notifications,
  active sessions, security activity. **Deliberately not included:** password/token hashes, recruiters' confidential notes about you (third-party content), other people's data.
  The export itself is audit-logged.
* **Deletion** — `POST /api/v1/account/deletion` (password required) → grace period (14 days by default, cancellable) → **anonymisation** by a daily job:
  e-mail replaced by `deleted-<id>@deleted.invalid`, name by "Deleted user", profile fields emptied, CVs and snapshots deleted (database + files, files only after commit),
  cover letters and message texts erased, notifications/preferences/tokens/queued e-mails deleted, all sessions revoked and realtime streams closed.
  Rows that other users rely on (a recruiter's pipeline, statistics, conversation structure) are kept without personal data.
* Blocked cases: administrators (must be handled by another admin), the sole owner of a company that still has other members (appoint another owner first).

## 3. Known gaps (be honest in a portfolio)
* **Backups** keep data for as long as the backup retention: after a deletion, an old backup still contains the person. Restoring a backup must be followed by re-running pending
  anonymisations (`users.anonymized_at`/deletion log) — procedure to document in DEPLOYMENT.md (backlog).
* Smart Match uses extracted CV text locally (no external service). Scores are derived data and disappear with the application text; historical `match_score` integers remain (no personal content).
* No e-mail is sent yet to confirm a deletion request (backlog).
* Message threads are two-sided: the other participant keeps their own messages; only the deleted user's texts are erased.
* Application-level encryption of the database is not implemented; rely on disk encryption and access control of the host.
* Log lines never contain passwords, tokens, CV text or full e-mail addresses (masked) — verified by code review, not by an automated scan yet.
