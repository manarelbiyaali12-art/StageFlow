"""Cross-split near-duplicate audit, not a substitute for provenance review.
Exact character 5-gram Jaccard on the same bounded text as the benchmark.
Outputs IDs, not private text. Quadratic in unique documents; refuses oversized inputs.
"""
import argparse, json
from pathlib import Path
from itertools import combinations, product
from independent_validation import canonical, text_window, load


def grams(text):
    t=canonical(text)
    return {t[i:i+5] for i in range(max(1,len(t)-4))}


def audit(splits, threshold=.85, max_documents=2000):
    if not 0 < threshold <= 1: raise ValueError('threshold must be in (0,1]')
    findings=[]; counts={}
    for field, ident in [('profile','candidate_id'),('offer','offer_id')]:
        groups={}
        for split, rows in splits.items():
            docs={}
            for row in rows:
                text=canonical(text_window(field,row[field]))
                docs.setdefault(text,row[ident])
            groups[split]=[(ident,grams(text)) for text,ident in docs.items()]
        if sum(map(len,groups.values()))>max_documents: raise ValueError('too many documents for exact audit; use a scalable independently validated method')
        counts[field]={s:len(docs) for s,docs in groups.items()}
        for a,b in combinations(groups,2):
            for (id1,g1),(id2,g2) in product(groups[a],groups[b]):
                if min(len(g1),len(g2))/max(len(g1),len(g2)) < threshold: continue
                score=len(g1 & g2)/len(g1 | g2)
                if score>=threshold: findings.append({'field':field,'split_a':a,'split_b':b,'id_a':id1,'id_b':id2,'jaccard':round(score,6)})
    return {'threshold':threshold,'unique_documents':counts,'finding_count':len(findings),'findings':findings,'status':'FAIL' if findings else 'PASS','limitations':'Heuristic only; paraphrases, translation and semantic duplicates may escape; provenance and temporal separation require independent evidence.'}


def main():
    p=argparse.ArgumentParser();p.add_argument('--dataset',type=Path,required=True);p.add_argument('--output',type=Path,required=True);p.add_argument('--threshold',type=float,default=.85);a=p.parse_args()
    report=audit(load(a.dataset),a.threshold)
    with a.output.open('x',encoding='utf8') as f: json.dump(report,f,indent=2,ensure_ascii=False)
    print(f"{report['status']}: {report['finding_count']} near-duplicate pairs")
    return 1 if report['finding_count'] else 0
if __name__=='__main__': raise SystemExit(main())
