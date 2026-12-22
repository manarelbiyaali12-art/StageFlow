"""Evaluate frozen text scorers on labelled pairs. Synthetic fixtures are NOT independent recruitment validation.
Optional local SentenceTransformer checkpoint: --model-dir /absolute/path. Never downloads a model.
"""
import argparse
import csv
import json
from pathlib import Path
import re
import subprocess
import unicodedata
import numpy as np
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.metrics import average_precision_score, roc_auc_score, precision_score, recall_score, f1_score

ROOT = Path(__file__).resolve().parents[1]

def normalize(text):
    return ''.join(c for c in unicodedata.normalize('NFKD', text.casefold()) if not unicodedata.combining(c))

def metrics(y, scores):
    available = np.isfinite(scores)
    if not available.any():
        return {"coverage": 0, "pairs_scored": 0}
    truth = y[available]; score = scores[available]; pred = score >= 0.60
    return {"pairs_scored": int(available.sum()), "coverage": float(available.mean()),
            "average_precision": float(average_precision_score(truth, score)) if len(set(truth)) > 1 else None,
            "roc_auc": float(roc_auc_score(truth, score)) if len(set(truth)) > 1 else None,
            "precision_at_0_60": float(precision_score(truth,pred,zero_division=0)),
            "recall_at_0_60": float(recall_score(truth,pred,zero_division=0)),
            "f1_at_0_60": float(f1_score(truth,pred,zero_division=0))}

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--pairs',type=Path,default=ROOT/'scripts/validation/matching_cases.tsv')
    parser.add_argument('--java-log',type=Path,default=ROOT/'deliverables/validation/v3_offline_java.txt')
    parser.add_argument('--model-dir',type=Path,help='Optional pre-downloaded local model; no network access.')
    parser.add_argument('--out',type=Path,default=ROOT/'deliverables/validation/v3_benchmark.json')
    a=parser.parse_args()
    with a.pairs.open(encoding='utf8') as h: rows=list(csv.DictReader(h,delimiter='\t'))
    ids=[r['case_id'] for r in rows]
    if len(ids)!=len(set(ids)): raise ValueError('duplicate case_id')
    y=np.array([int(r['relevant']) for r in rows]);
    if not set(y).issubset({0,1}): raise ValueError('labels must be 0/1')
    profiles=[r['profile'] for r in rows]; offers=[r['offer'] for r in rows]
    vectorizer=TfidfVectorizer(preprocessor=normalize,token_pattern=r'(?u)\b\w\w+\b',ngram_range=(1,2))
    # Fit unsupervised lexical baseline on the available offers, never on relevance labels.
    vectorizer.fit(offers)
    lexical=np.asarray(vectorizer.transform(profiles).multiply(vectorizer.transform(offers)).sum(axis=1)).ravel()
    observed={}
    for line in a.java_log.read_text().splitlines():
        if line.startswith('BENCH\t'):
            _,i,label,value=line.split('\t'); observed[i]=(int(label), float(value) if value!='null' else float('nan'))
    if set(observed)!=set(ids) or any(observed[i][0]!=int(r['relevant']) for i,r in zip(ids,rows)):
        raise ValueError('Java output must correspond to the input fixture IDs and labels')
    concepts=np.array([observed[i][1] for i in ids]); common=np.isfinite(concepts)
    report={'scope':'Synthetic, hand-authored diagnostic fixture; not real hiring outcomes or independent generalization evidence.',
            'pairs':len(rows),'positive':int(y.sum()),'negative':int((y==0).sum()),
            'lexical_tfidf':metrics(y,lexical),'lexical_same_covered_pairs':metrics(y[common],lexical[common]),
            'concepts_v3':metrics(y,concepts),
            'concepts_errors_at_0_60':[i for i,label,score in zip(ids,y,concepts) if np.isfinite(score) and (score>=.60)!=bool(label)],
            'concepts_abstentions':[i for i,score in zip(ids,concepts) if not np.isfinite(score)],
            'neural_model':{'status':'NOT_RUN','reason':'No local checkpoint supplied'}}
    if a.model_dir:
        from sentence_transformers import SentenceTransformer
        if not a.model_dir.is_dir(): raise ValueError('local checkpoint directory required')
        model=SentenceTransformer(str(a.model_dir.resolve()),local_files_only=True,trust_remote_code=False)
        p=model.encode(profiles,normalize_embeddings=True,show_progress_bar=False)
        o=model.encode(offers,normalize_embeddings=True,show_progress_bar=False)
        scores=np.einsum('ij,ij->i',p,o)
        report['neural_model']={'status':'EVALUATED_LOCAL_CHECKPOINT','metrics':metrics(y,scores),'same_covered_pairs':metrics(y[common],scores[common])}
    a.out.parent.mkdir(parents=True,exist_ok=True);a.out.write_text(json.dumps(report,indent=2,ensure_ascii=False)+'\n')
    print(json.dumps(report,indent=2,ensure_ascii=False))
if __name__=='__main__':main()
