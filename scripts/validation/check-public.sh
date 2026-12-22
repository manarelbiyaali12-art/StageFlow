#!/usr/bin/env bash
# Explicit staging/public origin; do not infer Google indexing from this check.
set -euo pipefail
base="${1:?Usage: check-public.sh https://your-authorized-domain [indexing|staging]}"
mode="${2:-staging}"
base="${base%/}"
if [[ "$base" != https://* ]]; then echo 'HTTPS origin required'; exit 1; fi
work=$(mktemp -d); trap 'rm -rf "$work"' EXIT
curl -fsS --max-time 15 "$base/" > "$work/home.html"
curl -fsS --max-time 15 "$base/robots.txt" > "$work/robots.txt"
for page in student recruiter admin login; do
  curl -fsSI --max-time 15 "$base/$page" | grep -qi 'x-robots-tag:.*noindex'
done
if [[ "$mode" == indexing ]]; then
  grep -qi 'Sitemap:' "$work/robots.txt"
  curl -fsS --max-time 15 "$base/sitemap.xml" > "$work/sitemap.xml"
  python3 - "$work/sitemap.xml" "$base" <<'PY'
import sys,xml.etree.ElementTree as E
r=E.parse(sys.argv[1]).getroot(); loc=[x.text for x in r.iter() if x.tag.endswith('}loc')]
assert loc and all(x.startswith(sys.argv[2]+'/') for x in loc), 'invalid sitemap origin'
PY
else
  grep -qx 'Disallow: /' "$work/robots.txt"
fi
printf 'HTTP and crawling configuration smoke checks passed. SSR, rich results and Search Console still require separate checks.\n'
