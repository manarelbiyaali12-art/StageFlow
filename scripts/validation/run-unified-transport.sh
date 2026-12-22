#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
work=$(mktemp -d); pid=''
trap 'if [[ -n "$pid" ]]; then kill "$pid" 2>/dev/null || true; wait "$pid" 2>/dev/null || true; fi; rm -rf "$work"' EXIT
export PYTHONDONTWRITEBYTECODE=1 PYTHONPATH="$PWD/ai-engine:$PWD/ai-engine/tests"
export STAGEFLOW_TESSDATA="${STAGEFLOW_TESSDATA:-/usr/share/tesseract-ocr/5/tessdata}"
export AI_ENGINE_TOKEN=$(python -c 'import secrets; print(secrets.token_urlsafe(48))')
python - "$work/cv.pdf" <<'PY'
import sys
from pathlib import Path
from test_documents import scanned_pdf, FR
Path(sys.argv[1]).write_bytes(scanned_pdf(FR))
PY
python - "$work/port" <<'PY' &
import sys
from pathlib import Path
from stageflow_nlp.server import BoundedServer, Handler
srv = BoundedServer(('127.0.0.1',0),Handler)
Path(sys.argv[1]).write_text(str(srv.server_port))
srv.serve_forever()
PY
pid=$!
for _ in {1..100}; do [[ -s "$work/port" ]] && break; sleep .1; done
port=$(cat "$work/port")
javac -d "$work" backend/src/main/java/dev/stageflow/ai/PrivateAiTransport.java scripts/validation/OfflinePrivateAiCheck.java
java -cp "$work" OfflinePrivateAiCheck "http://127.0.0.1:$port" "$AI_ENGINE_TOKEN" "$work/cv.pdf"
