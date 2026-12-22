#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
export PYTHONDONTWRITEBYTECODE=1
export STAGEFLOW_TESSDATA="${STAGEFLOW_TESSDATA:-/usr/share/tesseract-ocr/5/tessdata}"
for lang in eng fra ara; do test -f "$STAGEFLOW_TESSDATA/$lang.traineddata" || { echo "Missing OCR language $lang" >&2; exit 1; }; done
python -m unittest discover -s ai-engine/tests -v
(cd ai-evaluation && python -m unittest discover -v)
bash scripts/validation/run-offline-v3.sh
bash scripts/validation/run-offline-totp.sh
bash scripts/validation/run-unified-transport.sh
bash scripts/validation/test-career-plan.sh
if [[ -x frontend/node_modules/.bin/tsc ]]; then compiler=frontend/node_modules/.bin/tsc; else compiler=tsc; fi
"$compiler" --strict --noEmit --target es2022 frontend/src/app/i18n/en.ts frontend/src/app/i18n/fr.ts frontend/src/app/i18n/ar.ts
echo 'Isolated checks complete. Not a full-stack release gate.'
