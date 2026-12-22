#!/usr/bin/env bash
# Run against a local isolated demo only. Requires an installed Lighthouse CLI and Chrome.
set -euo pipefail
cd "$(dirname "$0")/../.."
command -v lighthouse >/dev/null || { echo 'Install the Lighthouse CLI in your trusted workstation first.' >&2; exit 1; }
mkdir -p deliverables/validation/lighthouse
for route in / /internships /how-it-works; do
  name=${route//\//-}; [[ "$name" != '-' ]] || name=home
  lighthouse "http://localhost:8081$route" --only-categories=performance,accessibility,best-practices,seo --output=json --output-path="deliverables/validation/lighthouse/$name.json"
done
