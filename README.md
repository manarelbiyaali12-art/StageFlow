> **Private Edition — Manar.** Windows: commencer par `LIRE_MOI_MANAR.md`. Le mode prive est le lancement Windows par defaut, sans donnees de demonstration. Les instructions de demo ci-dessous sont historiques / reservees aux tests.

> **R4 Unified Scientific Consolidation — NO-GO production.** Lire [GENESIS_R4_SCIENTIFIC_CONSOLIDATION_STATUS.md](GENESIS_R4_SCIENTIFIC_CONSOLIDATION_STATUS.md) et les preuves fraîches sous `deliverables/validation/r4-final-merge/`. Les sections suivantes sont historiques.

> **Genesis R4 — fusion des deux branches (NO-GO production).** Les résultats courants sont dans [GENESIS_R4_MERGED_STATUS.md](GENESIS_R4_MERGED_STATUS.md). Les sections ci-dessous et les médias sont historiques.

> **Genesis R4 — fusion ciblée, NO-GO production.** Lire [GENESIS_R4_STATUS.md](GENESIS_R4_STATUS.md) et les preuves fraîches sous `deliverables/validation/genesis-r4/`. Tous les anciens résultats et médias sont historiques.

> **Genesis R3 — NO-GO production.** Latest evidence and instructions: [GENESIS_R3_STATUS.md](GENESIS_R3_STATUS.md). Earlier badges, screenshots, reports and scores are historical.

> **Platinum RC2 — NO-GO production.** Lire [PLATINUM_RC2_STATUS.md](PLATINUM_RC2_STATUS.md) et [protocole de recette](docs/PLATINUM_RC2_ACCEPTANCE.md). Les statuts et résultats précédents restent historiques.

> **Platinum engineering candidate — NO-GO production.** Start with [PLATINUM_STATUS.md](PLATINUM_STATUS.md). All older statuses, media and metrics below are historical.

> **Current continuation: NO-GO.** Read [NEXT_IMPLEMENTATION_STATUS.md](NEXT_IMPLEMENTATION_STATUS.md) and [new validation guide](docs/RELEASE_VALIDATION_NEXT.md) first. Previous Unified metrics below are historical.

# StageFlow 3.0 — AI Recruitment Intelligence
## Unified Professional Edition — NO-GO production

**Your talent. Your future. Your flow.**

A student career workspace, recruiter ATS and administration portal. Angular / Spring Boot / MySQL with optional authenticated Python concept matching and bounded PDF OCR. This edition merges Validation Increment (which includes RC3 Consolidated) with selected RC4 stabilization changes. It is not a validated production release.

## Start here

Read [UNIFIED_STATUS.md](UNIFIED_STATUS.md) and [validation instructions](docs/UNIFIED_VALIDATION.md). On Windows with Docker Desktop, extract into a clean folder, open PowerShell at this root and run `powershell -ExecutionPolicy Bypass -File .\start-local.ps1`. This builds the local demo; no public exposure. The basic local stack does not enable the optional Python/MFA overlay. For the isolated integration stack follow the validation guide. Internet access and enough local RAM/disk are required for first-time image/dependency downloads.

The configured application stack requires Java 25 and Node 24 for host builds, or Docker Desktop for container builds. Do not change historical Flyway migrations. Demo records are fictional. The 9 migrations are unchanged from Validation Increment.

## Evidence and limits

Fresh evidence: `deliverables/validation/unified/`. 30 Python tests, 34 isolated Java matcher/scanner protocol assertions, 15 TOTP reference assertions, 9 authenticated Java/Python transport assertions passed. These are not a full-stack test. A 400-request loopback load exercise exposes 503 responses above two concurrent clients. The matching diagnostic uses 30 previously seen synthetic pairs, not an independent corpus; no trained model is certified.

Historical documentation, screenshots, videos and test results are retained for traceability; they are NOT evidence of this edition. See `docs/historical/`. Do not deploy publicly until the release gates pass. No paid services are required for local testing. GitHub Actions private-repository quotas may apply; keep spending disabled and run workflows deliberately.

## Genesis — validation partielle
Lire [GENESIS_STATUS.md](GENESIS_STATUS.md) avant de lancer. Les artefacts Platinum/ElevenLabs sont historiques.

## Genesis R2
Voir [GENESIS_R2_STATUS.md](GENESIS_R2_STATUS.md) : Skill Universe, audit des quasi-doublons et note académique. NO-GO production.
