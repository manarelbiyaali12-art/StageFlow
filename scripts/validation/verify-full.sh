#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
for cmd in java javac mvn node npm docker; do command -v "$cmd" >/dev/null || { echo "Missing: $cmd" >&2; exit 1; }; done
java -version; node -v; docker info --format '{{.ServerVersion}}'
bash scripts/validation/run-offline-v3.sh
(cd backend && mvn -B clean verify)
(cd frontend && npm ci && npx tsc --noEmit -p tsconfig.app.json && npm run build && npx ng test --watch=false --coverage)
# Full E2E is handled by .github/workflows/ci.yml or verify-local.ps1. Never wipe a user's database.
echo 'Backend/frontend checks completed. Run E2E separately against an isolated stack.'
