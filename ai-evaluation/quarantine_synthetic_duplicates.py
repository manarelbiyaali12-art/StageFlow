"""Diagnostic-only corpus without flagged cross-split documents. No independent validation.
Keep both endpoints out; use no labels for exclusion and preserve split assignments.
"""
import argparse,csv,json,hashlib
from pathlib import Path
from independent_validation import load,canonical,text_window
from near_duplicate_audit import audit

def quarantine(splits):
    before=audit(splits); rejected=set()
    for f in before['findings']:
        field=f['field']; key='candidate_id' if field=='profile' else 'offer_id'
        for side in ('a','b'):
            split=f['split_'+side]; ident=f['id_'+side]
            texts={canonical(text_window(field,r[field])) for r in splits[split] if r[key]==ident}
            rejected.update((split,field,t) for t in texts)
    rows=[r for split,rs in splits.items() for r in rs if not any((split,field,canonical(text_window(field,r[field]))) in rejected for field in ('profile','offer'))]
    return before,rows

def main():
    p=argparse.ArgumentParser();p.add_argument('--source',type=Path,required=True);p.add_argument('--output',type=Path,required=True);p.add_argument('--report',type=Path,required=True);p.add_argument('--confirm-synthetic-only',action='store_true',required=True);a=p.parse_args()
    source=load(a.source); before,rows=quarantine(source)
    with a.output.open('x',encoding='utf8',newline='') as f:
        w=csv.DictWriter(f,fieldnames=['candidate_id','offer_id','profile','offer','label','split']);w.writeheader();w.writerows(rows)
    cleaned=load(a.output);after=audit(cleaned)
    report={'scope':'synthetic diagnostic only; not independent; original split previously examined','source_sha256':hashlib.sha256(a.source.read_bytes()).hexdigest(),'derived_sha256':hashlib.sha256(a.output.read_bytes()).hexdigest(),'excluded_rows':sum(map(len,source.values()))-len(rows),'counts':{k:len(v) for k,v in cleaned.items()},'before':before,'after':after}
    with a.report.open('x',encoding='utf8') as f:json.dump(report,f,indent=2)
    print(json.dumps({k:report[k] for k in ('scope','excluded_rows','counts')},indent=2));print('audit:',after['status'],after['finding_count']);return int(after['status']!='PASS')
if __name__=='__main__':raise SystemExit(main())
