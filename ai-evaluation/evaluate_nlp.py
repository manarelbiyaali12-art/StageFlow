"""Re-run the 30-case synthetic diagnostic with the Python context-aware engine and compare with concepts-v3 (Java log).
Synthetic, hand-written fixtures: NOT independent evidence of hiring performance."""
import csv, json, sys
from pathlib import Path
import numpy as np
from sklearn.metrics import average_precision_score, roc_auc_score
ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "ai-engine"))
from stageflow_nlp import compare

rows = list(csv.DictReader((ROOT / "scripts/validation/matching_cases.tsv").open(encoding="utf8"), delimiter="\t"))
y = np.array([int(r["relevant"]) for r in rows]); ids = [r["case_id"] for r in rows]
new = np.array([np.nan if (s := compare(r["profile"], r["offer"])["score"]) is None else s for r in rows])
old = {}
for line in (ROOT / "deliverables/validation/v3_offline_java.txt").read_text(encoding="utf8").splitlines():
    if line.startswith("BENCH\t"):
        _, i, _l, v = line.split("\t"); old[i] = np.nan if v == "null" else float(v)
old = np.array([old[i] for i in ids])

def m(sc):
    ok = np.isfinite(sc); pred = sc[ok] >= .60
    return {"coverage": round(float(ok.mean()), 3), "scored": int(ok.sum()),
            "errors_at_0_60": [i for i, s, t in zip(np.array(ids)[ok], sc[ok], y[ok]) if (s >= .60) != bool(t)],
            "abstained": list(np.array(ids)[~ok]),
            "average_precision": round(float(average_precision_score(y[ok], sc[ok])), 3),
            "roc_auc": round(float(roc_auc_score(y[ok], sc[ok])), 3)}
rep = {"scope": "30 synthetic hand-written pairs; diagnostic only. The negation rules were written after looking at C27/C28, so these two cases are no longer held-out.",
       "concepts_v3_java_log": m(old), "python_context_engine": m(new)}
out = ROOT / "deliverables/validation/rc3/python_nlp_benchmark.json"
out.write_text(json.dumps(rep, indent=1, ensure_ascii=False), encoding="utf8"); print(json.dumps(rep, indent=1, ensure_ascii=False))
