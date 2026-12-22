> **R4 Unified Scientific Consolidation — NO-GO production.** Lire [GENESIS_R4_SCIENTIFIC_CONSOLIDATION_STATUS.md](GENESIS_R4_SCIENTIFIC_CONSOLIDATION_STATUS.md) et les preuves fraîches sous `deliverables/validation/r4-final-merge/`. Les sections suivantes sont historiques.

> **Genesis R4 — fusion des deux branches (NO-GO production).** Les résultats courants sont dans [GENESIS_R4_MERGED_STATUS.md](GENESIS_R4_MERGED_STATUS.md). Les sections ci-dessous et les médias sont historiques.

# ROADMAP — StageFlow

## Done
- **v1.0.0** — reference implementation (V1 Professional MVP + most of V2 Premium).
- **v1.1.0** — e-mail verification & password reset, outbox e-mails with preferences/reminders/digest, recruiting teams, SSE real time,
  EN/FR/AR + RTL, WCAG 2.2 AA fixes, Smart Match 2.0 (local hybrid) with honest evaluation, production Docker (Caddy HTTPS, backups, monitoring), CI with
  coverage/E2E/scans. See [CHANGELOG.md](CHANGELOG.md).

## Next (in priority order)
1. **Push & first CI run** — connect GitHub, push, fix whatever the first real GitHub Actions / CodeQL / Trivy run reports.
2. **Deploy** — choose a host after checking current prices (small VPS + `docker-compose.prod.yml` is ready), configure SMTP (SPF/DKIM), nightly off-site backups.
3. **Multi-instance readiness** (only if traffic needs it) — SSE fan-out via Redis pub/sub or MySQL polling; outbox claiming with `FOR UPDATE SKIP LOCKED`.
4. **Performance** — lazy-load translation dictionaries and locale data (initial bundle 536 KB → target < 480 KB); MySQL FULLTEXT for search.
5. **Smart Match evaluation with real data** — collect decisions, read the admin evaluation, then consider a local embedding model behind `SemanticAnalyzer`
   (keep the 20-point cap and explanations); profile snapshots at submission for leakage-free comparisons.
6. **Accessibility** — screen-reader session (NVDA / VoiceOver), translate the admin area, Arabic skill aliases.
7. **Security extras** — optional TOTP MFA for admins and recruiters; security e-mail on new device login.
8. **Career roadmap tracking** — let students turn project ideas into goals with progress.

## Learning roadmap (for rebuilding it yourself)
Phases 0 → 19 + lessons 1.1-A → 1.1-H in [docs/LEARNING_GUIDE.md](docs/LEARNING_GUIDE.md); concepts in [docs/LEARNING_GUIDE_CONCEPTS.md](docs/LEARNING_GUIDE_CONCEPTS.md).
