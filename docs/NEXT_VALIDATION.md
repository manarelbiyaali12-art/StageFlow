# Validation increment — RC3 Consolidated (NO-GO)

Base: `STAGEFLOW_3_0_RC3_CONSOLIDATED_NO_GO.zip`. This increment is not the Professional Final Release. Do not launch it publicly.

## Local evidence, independent of full stack

- `deliverables/validation/next/totp.txt`: 15 Java assertions using RFC 6238 SHA-1 reference vectors, Base32 decoding, six-digit input and time-window handling. Not a Spring integration test.
- `deliverables/validation/next/java-isolated.txt`: historical matcher/scanner checks rerun.
- `deliverables/validation/next/python-tests.txt`: 24 tests, including authenticated HTTP and scanned PDF OCR. The first root-directory test run failed on two worker imports; corrected the child working directory and reran all 24 from the root successfully.
- `deliverables/validation/next/load-ai-local.json`: 400 actual HTTP requests against the isolated service with 50 synthetic offers per call, 1/2/4/8/16 concurrent clients. The bounded service returns 503 under pressure. Full application throughput, latency, resource limits, load balancing and user experience are not measured here.

## Operator-enrolled TOTP — experimental, not complete MFA

New Flyway V9 adds an atomic last accepted time step and a session credential-version field. A fresh session is created only after password + TOTP when required. Access-token and refresh-token paths check the session version. Existing sessions without the configured version cannot access an MFA-enrolled account. An atomic SQL conditional update prevents a second use of the same or older step across instances. The production profile requires MFA for administrators, even when no key has been provisioned; they cannot log in until the operator provisions a key. A configured recruiter or student also requires TOTP. Email verification does not issue a session for enrolled users. The login form is localized in FR/EN/AR.

This is **operator-enrolled** TOTP only. Self-service enrollment/confirmation, recovery codes, recovery workflow, passkeys, enrollment management UI, complete threat review, database-backed integration tests, multi-instance configuration synchronization and operational procedures remain open. Changing/removing enrollment should be an operator-controlled maintenance operation with session revocation. Keep a documented recovery procedure and never bypass MFA. No secret is shipped for a real account. The RFC test fixture in CI is exclusively for ephemeral demo accounts.

For an isolated test, locally generate a unique secret using `python scripts/validation/provision-mfa.py --file .secrets/test.mfa-secrets`. Enter the email of a test account and manually enroll the key in an authenticator. Do not upload or paste this key, the file or screenshots of the authenticator. Restrict the file so only the container UID 10001 and authorized operator can read it. Windows bind-mount ACL behavior must be verified. Set `MFA_HOST_FILE` in a private environment file. Start an isolated demo instance using the existing development compose and `docker-compose.mfa.yml` overlay. Optional AI overlay also requires a separate `AI_ENGINE_TOKEN`. Restart all backend replicas together after changes. Production uses `docker-compose.prod.yml` plus the MFA overlay only after release approval.

## What the project owner can do now (no paid hosting needed)

1. Extract this archive into a clean folder, retaining hidden `.github` files. Create a **private** GitHub repository; inspect files for personal data and inherited documents before uploading. Never commit `.env`, `.secrets/`, actual CVs, or keys. Push the project, not the enclosing ZIP. Enable Actions.
2. In GitHub Actions, run **CI** and **Private AI and MFA validation** using Run workflow on the default branch. Existing CI runs Maven, Angular, ordinary Playwright and dependency checks; the second workflow tests the private service and special MFA/AI browser scenario on an ephemeral demo stack. They are newly edited and have NOT run here. Review failures and do not deploy on red.
3. Download the artifacts `backend-test-reports` (including Maven log + Surefire), `frontend-coverage`, `e2e-reports`, `python-evidence` and `private-ai-mfa-evidence` if available. Share the redacted logs and reports, not secrets, not real candidate data. If Actions cannot be used, run `scripts/validation/collect-backend.ps1` from a workstation with Java 25, Maven, Node 24 and Docker, and send its output.
4. For independent ML evaluation, supply a legally reusable, anonymized, human-labelled profile/offer pairing dataset plus provenance and license. Required CSV fields are described in `docs/RC3_CONSOLIDATION.md`. A skills taxonomy or CV-only corpus does not provide matching labels. No model training or semantic encoder download was performed in this increment.
5. After green builds, integration, independent scientific evaluation, security audit and frontend acceptance, choose a domain and authorized hosting account. Keep staging unindexed. Prepare real offer content, privacy review and SMTP configuration; then verify TLS and release gates. Submit sitemap only on the actual public domain via Search Console. Do not turn on indexing early.

## Release gates

| Requirement | Status |
|---|---|
| Full Maven/Surefire and Angular build | BLOCKED BY EXTERNAL REQUIREMENT — no Maven/Docker/JDK25, dependency DNS fails |
| Spring–Python browser acceptance | IMPLEMENTED BUT NOT VERIFIED — CI scenario added |
| Independent ML dataset and trained model | BLOCKED BY EXTERNAL REQUIREMENT — missing licensed labelled corpus |
| Embeddings in production | NOT IMPLEMENTED — no installed package/model weights or scientific validation |
| MFA | PARTIALLY IMPLEMENTED — TOTP primitives verified; operator enrollment and backend/UI code uncompiled; recovery/passkeys absent |
| Premium frontend | PARTIALLY IMPLEMENTED — localized OTP only in this increment, not a comprehensive redesign |
| Security audit | PARTIALLY IMPLEMENTED — source-level changes and tests, not independent audit |
| Load | PARTIALLY IMPLEMENTED — 400 isolated HTTP requests; complete platform load test remains |
| SSR and Google | NOT IMPLEMENTED in this increment — existing sitemap/robots retained, public SSR not delivered |
| Academic report/PPT/video | NOT IMPLEMENTED in this increment — deliberately deferred until verified application; inherited media are historical |
| HTTPS production/Search Console | BLOCKED BY EXTERNAL REQUIREMENT — no domain/host/account and release gates not passed |

**NO-GO**. This archive must be validated and corrected, not renamed Final Release. The historical RC3 four Maven failures are not resolved by evidence from this increment.
