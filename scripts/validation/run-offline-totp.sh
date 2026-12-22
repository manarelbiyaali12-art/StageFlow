#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
out=$(mktemp -d); trap 'rm -rf "$out"' EXIT
javac -d "$out" backend/src/main/java/dev/stageflow/security/Totp.java scripts/validation/OfflineTotpCheck.java
java -cp "$out" OfflineTotpCheck
