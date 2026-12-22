# Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| `ng build` fails with "Inlining of fonts failed … fonts.googleapis.com" (1.1.0) | the old index.html loaded Google Fonts and the build inlined them (needs internet) | fixed in 1.2.0: Inter and Manrope are self-hosted through `@fontsource` (no network at build time) |
| A new screen throws "Unable to resolve icon" at runtime although the build is green | the build does not check Lucide icon names | add the icon: `cd frontend && python3 scripts/gen-icons.py`, rebuild |
| After upgrading from 1.1.0 everybody stays logged in for ≤ 15 min with the old token | by design: pre-1.2.0 access tokens have no `sid` and expire naturally; V7 turns live refresh tokens into sessions | nothing to do |
| `401` on every call right after "Sign out everywhere" | the session is revoked server-side (expected) | sign in again |
| Flyway: "Validate failed … checksum mismatch" on V7 | V7 was edited after being applied | never edit an applied migration: add V9+ ; V7 is frozen, V8 is the corrective one |
| Password change answers 400 `wrong-current-password` | the current password is wrong (400 on purpose: a 401 would look like an expired session to the SPA) | retype it; 15 failed attempts lock the e-mail+IP for 15 minutes |
| Same e-mail received twice | at-least-once delivery: a dispatcher crashed after SMTP accepted the mail but before the row was marked SENT | expected and rare; see ADR-033 |
| `mvn` cannot download dependencies | no access to Maven Central (corporate proxy / restricted sandbox) | allow `repo.maven.apache.org`, or configure a mirror in `~/.m2/settings.xml` |
