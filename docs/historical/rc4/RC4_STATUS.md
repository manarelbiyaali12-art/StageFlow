# StageFlow 3.0 RC4 — Stabilization & OCR Integration

Status: RELEASE CANDIDATE / NO-GO production. Based exclusively on RC3 WIP. No Academy module added. The current environment has Java 21 and Node 22, no Maven or Docker. No external hosting credentials or natural voice service provided. Do not treat historical reports as RC4 verification.

## Executed in this preparation
- 25 Python unit tests passed (including real French OCR and PDF limits), `deliverables/validation/rc4/python-tests.log`.
- 34 JDK-only Java assertions passed for matching and simulated ClamAV protocol, `java-offline.log`.
- 8 JDK-only OCR transport assertions passed including real Java-to-Python scanned PDF extraction and malformed/oversized/failure responses, `ocr-transport.log`.
- 30-case synthetic diagnostic: Python AP/AUC 1.0 on 26/30 covered cases only, not independent data, not a hiring probability and not a new learned model. Historical Java benchmark is labeled as such.
- YAML and XML parsed; no Compose runtime validation.

## Changed sources
- Java and Python concept extraction: additive 'not only', comma scope, explicit levels and contradictory evidence. Still heuristic and imperfect; default hybrid mode preserved.
- Missing/blank JWT session IDs fail closed. Integration test expects 401 for revoked access token, tests another protected route and preserves owner access. Actual four prior Maven failures remain unverified; the fourth has no diagnostic report. Existing mail mocks from RC3 preserved.
- Optional internal OCR microservice, Java transport, upload hook, Compose overlay and documentation. Real ClamAV required when enabled; no new migration. No change to historical backfill.
- Messaging route wrappers lazy loaded; public detail noindex during loading corrected; API noindex header added. No measured new frontend bundle or browser test.
- Existing reports, slides, videos and screenshots retained as historical (not refreshed). See `docs/RC4_OCR_AND_VALIDATION.md` for reproduction, release gates and public launch.

## Not completed
Full Maven/Angular builds, E2E, real ClamAV stack, Docker image build, MFA/passkeys, sentence-transformer embeddings, trained models, full Python ranking integration, Career Copilot, independent data evaluation, SSR, performance/load/pentest, public deployment and search indexing, new academic report and media. No claim of commercial readiness.
