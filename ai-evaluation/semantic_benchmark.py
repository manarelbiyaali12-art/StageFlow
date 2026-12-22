"""Offline-only evaluation of a pinned local SentenceTransformer model on labelled relevance pairs.
No production use, external API, remote model loading or implicit download. Never use hiring outcomes as relevance labels.
"""
import argparse, json, hashlib
from pathlib import Path
import numpy as np
from sklearn.metrics import average_precision_score, roc_auc_score
from independent_validation import load
from ranking_metrics import ranking_metrics


def pair_scores(encoder, rows, batch_size=16):
    scores=[]
    for i in range(0,len(rows),batch_size):
        block=rows[i:i+batch_size]
        # Use bounded inputs and normalized vectors. Encoder truncation must be documented in report.
        a=np.asarray(encoder.encode([r['profile'][:65000] for r in block],normalize_embeddings=True,show_progress_bar=False))
        b=np.asarray(encoder.encode([r['offer'][:10000] for r in block],normalize_embeddings=True,show_progress_bar=False))
        if a.ndim!=2 or a.shape!=b.shape or a.shape[0]!=len(block) or not np.isfinite(a).all() or not np.isfinite(b).all():
            raise ValueError('invalid encoder output')
        scores.extend(np.clip(np.einsum('ij,ij->i',a,b),-1,1).tolist())
    return np.asarray(scores)


def model_manifest(folder):
    files=[]
    for p in sorted(folder.rglob('*')):
        if p.is_file():
            h=hashlib.sha256()
            with p.open('rb') as f:
                for chunk in iter(lambda:f.read(1024*1024),b''): h.update(chunk)
            files.append({'path':p.relative_to(folder).as_posix(),'sha256':h.hexdigest()})
    if not files: raise ValueError('empty model folder')
    return files


def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('--dataset',type=Path,required=True); p.add_argument('--encoder',type=Path,required=True)
    p.add_argument('--encoder-manifest',type=Path,required=True); p.add_argument('--provenance',required=True); p.add_argument('--output',type=Path,required=True)
    args=p.parse_args()
    if args.output.exists(): raise SystemExit('Choose an unused output file')
    splits=load(args.dataset)
    from near_duplicate_audit import audit
    if audit(splits)['status'] != 'PASS': raise SystemExit('Cross-split near duplicates: semantic evaluation blocked')
    from stageflow_nlp.model_integrity import verify_manifest
    verify_manifest(args.encoder,args.encoder_manifest)
    if not args.encoder.is_dir(): raise SystemExit('Missing local encoder directory')
    from sentence_transformers import SentenceTransformer
    encoder=SentenceTransformer(str(args.encoder.resolve()),local_files_only=True,trust_remote_code=False,device='cpu',model_kwargs={'use_safetensors':True})
    # Frozen model selected in advance. Evaluate on validation and one untouched holdout.
    result={'scope':'frozen semantic relevance research, not hiring probability','dataset_sha256':hashlib.sha256(args.dataset.read_bytes()).hexdigest(),'provenance':args.provenance,'model_files':model_manifest(args.encoder),'max_seq_length':encoder.max_seq_length,'splits':{}}
    for split in ('val','test'):
        rows=splits[split]; y=np.array([int(r['label']) for r in rows]); s=pair_scores(encoder,rows)
        result['splits'][split]={'n':len(rows),'AP':float(average_precision_score(y,s)),'ROC_AUC':float(roc_auc_score(y,s)), 'ranking':ranking_metrics(rows,s)}
    args.output.parent.mkdir(parents=True,exist_ok=True)
    with args.output.open('x',encoding='utf8') as f: json.dump(result,f,ensure_ascii=False,indent=2)
if __name__=='__main__': main()
