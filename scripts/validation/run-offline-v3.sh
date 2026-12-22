#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
src=backend/src/main/java/dev/stageflow
javac -encoding UTF-8 -d "$out" "$src/matching/text/ConceptMatcher.java" "$src/matching/MatchResult.java" "$src/matching/ConceptScore.java" "$src/student/ClamdClient.java" scripts/validation/OfflineV3Check.java
java -cp "$out" dev.stageflow.matching.OfflineV3Check scripts/validation/matching_cases.tsv
