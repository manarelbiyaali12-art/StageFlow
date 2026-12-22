#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
root=$PWD
out="$root/deliverables/validation/local-$(date -u +%Y%m%d-%H%M%S)"
mkdir -p "$out"
command -v java mvn docker
cd backend
set +e
mvn -B -l "$out/maven-verify.log" clean verify
rc=$?
set -e
if [[ -d target/surefire-reports ]]; then cp -a target/surefire-reports "$out/"; fi
if [[ -d target/site/jacoco ]]; then cp -a target/site/jacoco "$out/"; fi
printf '%s\n' "$rc" > "$out/exit-code.txt"
printf 'Evidence: %s\n' "$out"
exit "$rc"
