# StageFlow Unified Career Intelligence — reliability update

**NO-GO for public deployment.** Base: `STAGEFLOW_3_0_UNIFIED_CAREER_VALIDATION_NO_GO.zip`. This is an incremental improvement, not a validated new product release.

## Changes and evidence

| Area | Change | Validation |
|---|---|---|
| Research pipeline | Macro candidate-level MAP, Precision@K, Recall@K, NDCG@K; tie-aware scores; group inclusion/exclusion counts; strict CSV validation and normalized identifier duplicate/leakage checks; train/validation AP gap; frozen encoder baseline on holdout | 13 Python research tests pass, including a 60-row temporary synthetic end-to-end training fixture. No external corpus or actual neural weights. |
| Private AI HTTP | Reject duplicate authorization/content-type headers; validate all offer IDs and full batch before processing; bounded total body read budget; per-instance connection semaphore | 36 Python tests pass, including existing OCR and HTTP tests; 9 isolated Java-to-Python transport assertions pass. |
| PDF worker | Restricted environment allowlist; configured OCR tessdata propagated; conservative whole-file active-name heuristic including escaped PDF names | Regressions pass including actual OCR of a scanned fixture. Not a malware scanner, sandbox certification or complete PDF parser. Mandatory backend ClamAV still needs real verification. |
| Career Insights | Localized static screen and skill-family/level labels FR/EN/AR; responsive overview using backend counts; refresh and request lifecycle; explicit zero-data state; correct registered icons | Strict TypeScript dictionary compilation and 6 pure career-plan assertions pass. Angular component, templates and visual browser rendering NOT compiled/tested. API-provided catalogue names and project suggestions remain in their supplied languages. |
| Load | Warm and unique-text stress scenarios, 400 requests each, 50 synthetic offers/request, up to 16 concurrent clients | 800/800 HTTP successes in this run. Scenarios were run concurrently on the same host, so not a controlled before/after comparison. At 16 clients, p95 ~1 second; not full-stack performance. |
| Regression / CI | Research regression tests added to existing private AI validation workflow; Docker-only Windows smoke/evidence collection script | Workflows/PowerShell script prepared but not executed here. |

Fresh evidence is under `deliverables/validation/hardening/`: 36 Python service/document/NLP tests, 13 research tests, 34 isolated Java matcher/scanner protocol assertions (simulated scanner), 15 isolated TOTP assertions, 9 Java/Python transport assertions, 6 standalone TypeScript career planning assertions. 113 isolated checks in total; this is **not** the complete platform test suite. Translation dictionary compilation also passed.

## Scientific limitations

No independent labelled corpus, trained production model or real SentenceTransformer checkpoint is shipped. The synthetic fixture validates the train/validation/test pipeline and report contract only; all resulting fixture artifacts are deleted. Ranking metrics are macro averages over candidates with at least two judged offers and at least one relevant offer. Recall is limited to judged offers, not the complete catalogue. Precision denominator is min(K, number of judged offers). Tied scores use averaged relevance, and excluded groups are counted. Pooled validation AP remains the predeclared selection metric. Historical hiring outcomes are not automatically suitable relevance labels.

## Still blocking production

- Java 25/Maven/Docker/full Angular dependencies are unavailable here. The historical four Maven failures are not confirmed corrected. Full Spring/MySQL/Python and Playwright tests are not run.
- Self-service MFA/recovery/passkeys, real independent training, production embeddings, complete frontend redesign, SSR, full platform load, Lighthouse and independent security audit are incomplete.
- Academic reports/slides/videos are historical; no new final deliverables are claimed before application acceptance.
- No authorized public host/domain or Search Console access. Do not enable indexing or expose the demo or real CVs. Budget remains 0; free permanent hosting is not guaranteed.

## Next actionable step on Windows

From the project root with Docker Desktop running, stop other local demo stacks first (fixed loopback ports), then run:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\validation\docker-only-check.ps1 -WithAI
```

The new script uses a unique disposable Compose project and random demo-only secrets, builds the images, waits for health checks, tests public home/API/CSP, records logs, then removes only its own test volumes. It does not require Maven or Node installed on the host; it needs Docker Desktop and Internet for dependency downloads. It is a smoke check, not Maven unit tests, full E2E or MFA validation. It was not executable in this environment. Review/redact logs before sharing. Use existing GitHub Actions for full Maven/Surefire, Angular and browser reports. See `docs/RELEASE_VALIDATION_NEXT.md`.
