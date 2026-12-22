"""Compare current isolated Java and Python on historical synthetic fixtures only."""
import csv,json,sys,math
from pathlib import Path
from sklearn.metrics import average_precision_score,roc_auc_score
ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/'ai-engine'))
from stageflow_nlp import compare
with (ROOT/'scripts/validation/matching_cases.tsv').open(encoding='utf-8') as f: rows=list(csv.DictReader(f,delimiter='\t'))
java={}
for line in (ROOT/'deliverables/validation/unified/java-offline.log').read_text().splitlines():
    if line.startswith('BENCH\t'):
        _,i,_,v=line.split('\t');java[i]=None if v=='null' else float(v)
def summarize(scores):
    covered=[(r,s) for r,s in zip(rows,scores) if s is not None and math.isfinite(s)]
    y=[int(r['relevant']) for r,_ in covered]; s=[s for _,s in covered]
    return {'covered':len(covered),'total':len(rows),'coverage':len(covered)/len(rows),'average_precision':float(average_precision_score(y,s)) if len(set(y))==2 else None,'roc_auc':float(roc_auc_score(y,s)) if len(set(y))==2 else None,'abstentions':[r['case_id'] for r,v in zip(rows,scores) if v is None]}
print(json.dumps({'scope':'historical hand-written synthetic fixtures, used during rule development; neither independent nor hiring probabilities; metrics conditional on coverage','java':summarize([java[r['case_id']] for r in rows]),'python':summarize([compare(r['profile'],r['offer'])['score'] for r in rows])},indent=2))
