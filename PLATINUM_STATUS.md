# StageFlow 4.0 — AI Career Intelligence Platinum | Consolidated engineering candidate

**Release gate: NO-GO for public production; full local acceptance pending.**

This is a targeted engineering merge of Unified Career Hardened and RC5 Engineering Release, not a completed 4.0 production release. It preserves the underlying Angular/Spring/MySQL versions and all nine existing Flyway migrations. No real CV or external recruitment corpus was used.

## Changes

- Restore the RC5 writable transaction for `DataExportService.export`: personal data export and `DATA_EXPORTED` audit insert are atomic. Restore the stronger privacy test requiring HTTP 200, format, own email, absence of another user's email and audit row.
- Preserve Hardened's team session-revocation assertions, TOTP authorization tests, and existing email claim mocks. Four historical Maven failures have source/test corrections, but the full Maven suite has not been executed after the merge.
- Combine the two rule-based Career Copilot modules: market demand planning in Career Insights and offer-specific priorities/strengths in the match panel. Restore FR/EN/AR strings and pure TypeScript regressions; Angular template/runtime verification remains open.
- Recover RC5 indexed alias matching while preserving Hardened's bounded private HTTP service, duplicate header rejection, offer cache, OCR worker isolation and PDF checks. No changes to the actual recruitment decision policy.
- Restore the optional local-only SentenceTransformer adapter with shape, finite and unit-norm validation, and use it in the independent supervised research pipeline. Add its mock tests and optional requirements file. No actual checkpoint or independent corpus is bundled. Retain MAP, Precision@K, Recall@K, NDCG@K, AP selection, split leakage checks and synthetic fixture test.
- Recover the RC5 fusion presentation/report/storyboard and validation logs for historical reference. They are not newly generated or proof of Platinum acceptance.

## Fresh evidence

All seven isolated check commands exited 0 in this environment (see `deliverables/validation/platinum/`). 120 tests/assertions: 38 Python NLP/OCR/HTTP tests (including OCR to matching), 15 research tests (including two mock encoder tests and synthetic training fixture), 34 isolated Java matcher/scanner assertions, 15 TOTP reference assertions, 9 authenticated Java/Python transport assertions, 9 pure TypeScript career-planning assertions. Three translation dictionaries type-checked successfully. Java scanner checks simulate the scanner. No Spring or database in isolated Java checks.

A fresh sequential loopback HTTP benchmark with repeated synthetic offer texts measured median 0.82 ms (1 offer), 0.96 ms (50 offers), 1.79 ms (300 offers), 12 requests each. This is warm-cache single-client component timing, not an end-to-end or cold load benchmark. Historical 800-request Hardened measurements remain historical, not rerun here.

Environment: OpenJDK 21, Python 3.13.5, Node 22.16.0, global TypeScript 5.8.3. Maven, JDK 25, Docker, Angular dependencies and local neural weights unavailable. No claim of 139/139 Maven tests, Angular production build or Playwright results. No real antivirus certification.

## Windows acceptance sequence

1. Extract to a new directory, enter `STAGEFLOW`. Use a development PC with Docker Desktop, JDK 25, Maven and compatible Node 24; first-time dependency downloads need Internet.
2. Run `powershell -ExecutionPolicy Bypass -File .\scripts\validation\collect-backend.ps1` and inspect reports for the historical privacy/team/email cases.
3. Run `powershell -ExecutionPolicy Bypass -File .\verify-local.ps1` to check Maven, Angular, and browser against a disposable local Compose project. Stop other local demo stacks first to prevent port collisions. Never point tests at production.
4. Run `powershell -ExecutionPolicy Bypass -File .\scripts\validation\docker-only-check.ps1 -WithAI` for private AI smoke. For MFA/AI end-to-end use the `private-ai-mfa.yml` workflow on an authorized private GitHub repository (or follow `docs/RELEASE_VALIDATION_NEXT.md`). Check every job; the smoke check alone cannot establish release readiness.
5. Start a fictional local demo with `powershell -ExecutionPolicy Bypass -File .\start-local.ps1`; open http://localhost:8081. AI/MFA overlays are optional and require their own setup. Do not use real CVs or public exposure.

## Open release gates

- Full Spring/MySQL test suite, Angular build, Playwright, visual review and integrated private AI/MFA; verify all four historical failures actually pass.
- Independent, licensed and annotated multilingual relevance corpus and real local model weights; execute independent research only after provenance, splits and labels are approved. See `docs/INDEPENDENT_CORPUS_PLAN.md` and `ai-evaluation/requirements-neural.txt`.
- Self-service MFA enrollment/recovery/passkeys, full security audit, real antivirus, full-stack performance and Lighthouse, SSR/SEO and accessible premium redesign.
- Updated academic 60–80 page report, updated slide deck and fresh natural female narration/video after acceptance. Existing media remain historical.
- Public HTTPS deployment and Search Console require an authorized host/domain/account and security acceptance. No public deployment made.

**Decision:** use this consolidated candidate as the single development base. Retain the originals for rollback. Do not remove the NO-GO gate until the evidence above is complete.
