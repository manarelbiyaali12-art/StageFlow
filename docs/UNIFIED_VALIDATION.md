# Validation on Windows + GitHub, zero spending target

1. Extract the ZIP into a clean path, retaining .github. Start Docker Desktop. In the project root run `docker info` and `docker compose version`. For a basic local demo use `powershell -ExecutionPolicy Bypass -File .\start-local.ps1`, then open http://localhost:8081. Do not expose the development port to the internet. Use `stop-local.ps1` to stop the local stack. Never delete existing volumes merely to test.
2. To verify the optional AI and operator-enrolled MFA overlay, follow [NEXT_VALIDATION.md](NEXT_VALIDATION.md). That document's older release label is historical; the commands for this retained configuration still apply. Use a fresh isolated demo instance, unique private AI/JWT secrets, and a separate local operator-enrolled test account. Do not paste tokens, MFA seeds, real CVs or .env into chat or Git.
3. Create a private GitHub repository. Before committing, review inherited reports/videos for personal data and run `git status --short`, `git add .`, `git diff --cached --stat`. Confirm .env, .secrets, real CVs and other sensitive files are excluded. Push only reviewed project contents, not the outer ZIP. Set billing/spending controls to prevent charges; check Actions quota. CI runs on main pushes; Private AI and MFA validation can be dispatched manually. CodeQL is now manual; availability in private repos depends on plan. Do not enable paid services.
4. Run CI first. Download backend-test-reports, frontend-coverage, e2e-reports. If CI passes, run Private AI and MFA validation; download python-evidence and private-ai-mfa-evidence. If failures occur, save actual logs rather than disabling tests. Redact personal data and secrets before sharing. The full Java, Angular and Playwright builds were not executable in the preparation environment.
5. On a workstation with Java 25, Maven and Node 24 installed, `powershell -ExecutionPolicy Bypass -File .\scripts\validation\collect-backend.ps1` gathers Maven/Surefire evidence. `verify-local.ps1` tests the regular stack in an isolated temporary project; the AI/MFA integration needs its separate workflow. The shell scripts for isolated tests need Bash, Python, Java, Tesseract and Poppler.
6. For an independent matching evaluation, provide an anonymized, licensed, independently labelled profile/offer corpus and its provenance as specified in RC3_CONSOLIDATION.md. Do not reuse historical synthetic cases as a test of generalization. A public skills taxonomy alone is not a labelled ranking dataset.
7. Only after GO: choose a hosting option with sufficient RAM, persistent DB/CV storage and backups, configure DNS, HTTPS, SMTP, secrets, privacy requirements, verify production and then submit the sitemap through Google Search Console. A free public demo is not equivalent to durable production hosting. Keep private data and staging inaccessible; noindex is not access control. Google indexing is not guaranteed.

## Fresh evidence reproduction (Linux/CI)

```
STAGEFLOW_TESSDATA=/usr/share/tesseract-ocr/5/tessdata python -m unittest discover -s ai-engine/tests -v
bash scripts/validation/run-offline-v3.sh
bash scripts/validation/run-offline-totp.sh
bash scripts/validation/run-unified-transport.sh
python scripts/validation/load-ai-local.py
python ai-evaluation/evaluate_unified.py
```
Install the project's test requirements and appropriate OCR language data first. Benchmark script reads the current saved Java diagnostic log; regenerate that log if sources change. The new transport script generates temporary synthetic test PDFs and tokens and cleans up the service.
