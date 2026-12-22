# RC4 — private OCR and stabilization

## Local startup (Windows)
Use `start-local.ps1` as before. The default configuration is unchanged (hybrid Java matching, OCR disabled). To select the improved concept engine set `MATCHING_MODE=concepts` in `.env`, rebuild, and retest. No neural model is claimed. The Python engine is an offline comparator; the integrated Python component is document OCR.

After creating `.env` with the standard startup script, optionally enable OCR using:

```powershell
docker compose -f docker-compose.yml -f docker-compose.ocr.yml up -d --build --wait --wait-timeout 300
```

ClamAV signatures must finish downloading before uploads work; failed scanner calls reject uploads. The service has no published port, is connected to the backend through an internal network, and runs as a non-root user with a read-only root filesystem, bounded CPU, RAM, PIDs and temporary storage. The backend sends the already validated/scanned PDF only if its text layer is empty or shorter than 40 characters. Historic backfills do not submit documents to OCR. The backend limits concurrent OCR requests to one per instance and falls back to PDFBox on failure, timeout or overload. OCR only reads up to six pages; the entire service request has a 22-second worker deadline, and the Java client has a 27-second deadline. Large/malformed documents can abstain. This design has not been load-tested. The extracted text is stored using the existing CV retention policy. No external AI API is used. Temporary files are deleted by the server even when a timed-out worker is killed.

To stop the optional stack (without deleting data):

```powershell
docker compose -f docker-compose.yml -f docker-compose.ocr.yml down
```

For a regular local build use `verify-local.ps1`. If Maven fails, run `collect-backend-reports.ps1` and review the resulting ZIP before sharing. Do not skip failures or relax assertions to obtain a green build.

## Reproduce isolated checks on Linux
Install JDK 21+ and Python, Poppler, Tesseract (fra/eng/ara) and DejaVu Sans. Use an isolated virtualenv. Install `ai-engine/requirements.txt` plus Pillow and reportlab for the synthetic test fixtures; numpy and scikit-learn for the diagnostic benchmark.

```bash
STAGEFLOW_TESSDATA=/usr/share/tesseract-ocr/5/tessdata python -m unittest discover -s ai-engine/tests -v
bash scripts/validation/run-offline-v3.sh
bash scripts/validation/run-rc4-ocr.sh
python ai-evaluation/evaluate_nlp.py
```

The OCR transport script starts a loopback-only HTTP service on a temporary port, generates a synthetic scanned CV, compiles the JDK-only Java client, validates actual OCR and failure paths, and cleans up. The JDK-only tests do not validate dependency injection, Spring Security, MySQL, the full application or real ClamAV. Run the full stack on a compatible machine.

## Release gates
- Re-execute all Maven tests and inspect the four historical failures; a revoked access token must yield 401, while a valid token without sufficient authorization yields 403. New tests must fail if access is still allowed. Old tokens missing a session identifier now require reauthentication.
- Run Angular build/test and Playwright from scratch; verify lazy messaging routes and public offer metadata. RC3 logs are historical.
- Run a scanned-CV upload as a student using the OCR overlay with a real ClamAV instance; verify status, extracted text, matching and deletion. Test scanner downtime, concurrent upload, timeouts, large images and backup/restore.
- Perform independent matching evaluation with consented/deidentified data, split by candidate/company and time where practical, independent labels, coverage plus ranking metrics and subgroup checks. Do not use AI to reject applicants automatically.
- Finish MFA/passkeys, trained embeddings, independent security review, SSR or prerendering, performance measurements, accessibility checks, updated media and full report. Do not enable production indexing yet.

## Google publication (not executed)
The existing production stack uses Caddy for HTTPS, and the backend generates robots.txt and sitemaps. Choose a real domain and server, configure DNS, fill `.env.prod` with unique strong secrets and real SMTP details, disable demo data and validate production health/security. Use the existing `docs/PUBLIC_LAUNCH.md` and `docs/DEPLOYMENT.md`. Keep `SEO_INDEXING_ENABLED=false` until the public pages, legal notices and real offers are ready. After enabling indexing, verify robots.txt and sitemap.xml via HTTPS, verify domain ownership in Google Search Console, submit the sitemap and inspect sample public URLs. No promise of indexing or ranking. Private areas remain protected by authentication, not robots.txt. The API also has a noindex header on the main Nginx API location. The app remains a client-rendered SPA; SSR is not included. For OCR in production, use `-f docker-compose.prod.yml -f docker-compose.ocr.yml --env-file .env.prod` only after validating the baseline production stack, image digests, dependencies and network isolation.
