"""Explicit local checkpoint verification; no network or executable model code."""
import argparse, hashlib, json, sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'ai-engine'))
from stageflow_nlp.embeddings import LocalEncoder

def verify(path, approved_manifest):
    from stageflow_nlp.model_integrity import verify_manifest
    verify_manifest(path,approved_manifest)
    path=path.resolve(strict=True)
    weights=list(path.rglob('*.safetensors'))
    if not weights: raise ValueError('No safetensors weights; use a trusted local checkpoint')
    manifest={}
    for p in sorted(path.rglob('*')):
        if p.is_file():
            with p.open('rb') as f: manifest[str(p.relative_to(path))]=hashlib.file_digest(f,'sha256').hexdigest()
    model=LocalEncoder(path)
    a=['Java Spring Boot backend','développement logiciel Java','تحليل البيانات باستخدام بايثون']
    b=['Java Spring Boot backend','Java software development','data analysis with Python']
    negative=['gestion des achats et comptabilité']*3
    positive=model.similarities(a,b); unrelated=model.similarities(a,negative)
    if abs(float(positive[0])-1)>1e-3: raise ValueError('Self similarity failed')
    return {'files_sha256':manifest,'positive_cosines':positive.tolist(),'unrelated_cosines':unrelated.tolist(),'scope':'local weights and finite normalized embeddings; illustrative multilingual probe, not independent evaluation'}
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('checkpoint',type=Path);p.add_argument('output',type=Path);p.add_argument('--manifest',type=Path,required=True);a=p.parse_args()
    report=verify(a.checkpoint,a.manifest)
    with a.output.open('x',encoding='utf8') as f: json.dump(report,f,indent=2)
