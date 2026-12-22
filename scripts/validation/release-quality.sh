#!/usr/bin/env bash
# Use only against a dedicated local demo or authorized staging server. No production data.
set -euo pipefail
cd "$(dirname "$0")/../.."
base="${1:?Usage: release-quality.sh http://127.0.0.1:8081 --authorized-staging}"
[[ "${2:-}" == --authorized-staging ]] || { echo 'Explicit staging authorization required' >&2; exit 2; }
base="${base%/}"
python3 - "$base" <<'PY'
import sys
from urllib.parse import urlsplit
u=urlsplit(sys.argv[1])
if u.scheme not in ('http','https') or not u.hostname or u.username or u.password or u.path or u.query or u.fragment: raise SystemExit('Provide origin only')
if u.scheme=='http' and u.hostname not in ('localhost','127.0.0.1','::1'): raise SystemExit('Non-local origin requires HTTPS')
PY
for cmd in curl lighthouse k6; do command -v "$cmd" >/dev/null || { echo "BLOCKED: missing $cmd" >&2; exit 2; }; done
out="$(mktemp -d "$PWD/deliverables/validation/quality-XXXXXXXX")"
echo "Evidence directory: $out"
# Never include cookies, real users or auth headers. Public pages only.
curl -fsS --max-time 10 "$base/api/v1/internships?size=1" >/dev/null
rc=0
for route in / /internships /companies; do
  name=${route#/}; name=${name:-home}
  lighthouse "$base$route" --quiet --only-categories=performance,accessibility,best-practices,seo --output=json --output-path="$out/lighthouse-$name.json" --chrome-flags='--headless' >"$out/lighthouse-$name.log" 2>&1 || rc=1
done
STAGEFLOW_BASE_URL="$base" k6 run --summary-export "$out/k6-summary.json" scripts/validation/load-public.js >"$out/k6.log" 2>&1 || rc=1
# Pre-release target, not a certification. Missing reports fail closed.
python3 - "$out" <<'PY' || rc=1
import json,sys,pathlib
p=pathlib.Path(sys.argv[1]); thresholds={'performance':.90,'accessibility':.95,'best-practices':.95}
for name in ('home','internships','companies'):
    data=json.loads((p/f'lighthouse-{name}.json').read_text()); assert not data.get('runtimeError'),name
    for category,minimum in thresholds.items():
        score=data['categories'][category]['score']; assert score is not None and score>=minimum,(name,category,score)
    # No SEO score threshold in staging, because noindex is intentional.
    print(name,{k:v.get('score') for k,v in data['categories'].items()})
PY
printf '%s\n' "$rc" > "$out/exit-code.txt"
exit "$rc"
