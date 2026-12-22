#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
command -v docker >/dev/null || { echo 'Install Docker Engine and Compose v2 first.' >&2; exit 1; }
docker info >/dev/null
docker compose version
if [[ ! -f .env ]]; then
  umask 077
  python3 - <<'PY'
from pathlib import Path
import secrets,re
s=Path('.env.example').read_text()
for key in ('JWT_SECRET','DB_PASSWORD','MYSQL_ROOT_PASSWORD'):
 s=re.sub(r'^'+key+r'=.*$',key+'='+secrets.token_urlsafe(48),s,flags=re.M)
with open('.env','x') as f: f.write(s)
PY
fi
docker compose config --quiet
docker compose up -d --build --wait --wait-timeout 300
printf 'Local demo (fictional seed data): http://localhost:8081\nMailpit: http://localhost:8025\n'
