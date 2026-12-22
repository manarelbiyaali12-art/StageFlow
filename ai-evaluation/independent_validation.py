"""Train/evaluate candidate-offer relevance using a separately licensed, labelled corpus.
No input data shipped. CSV columns: candidate_id, offer_id, profile, offer, label, split.
Splits must be fixed in advance (train, val, test) and both candidate/offer-disjoint.
Scores are relevance estimates, not hiring probabilities. Never use for automated rejection.
"""
import argparse, csv, hashlib, json, sys, unicodedata
from pathlib import Path
import numpy as np
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import average_precision_score, roc_auc_score, brier_score_loss
from sklearn.dummy import DummyClassifier
from sklearn.ensemble import RandomForestClassifier
from sklearn.pipeline import make_pipeline
from sklearn.preprocessing import StandardScaler
import joblib
from ranking_metrics import ranking_metrics
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'ai-engine'))
from stageflow_nlp import compare


PROFILE_LIMIT = 65000
OFFER_LIMIT = 10000


def canonical(value):
    return ' '.join(unicodedata.normalize('NFKC', value).casefold().split())


def text_window(key, value):
    return value[:PROFILE_LIMIT if key == 'profile' else OFFER_LIMIT]


def load(path):
    fields = {'candidate_id', 'offer_id', 'profile', 'offer', 'label', 'split'}
    with path.open(encoding='utf-8-sig', newline='') as f:
        reader = csv.DictReader(f)
        if not reader.fieldnames or len(set(reader.fieldnames)) != len(reader.fieldnames) or not fields <= set(reader.fieldnames):
            raise ValueError('missing or duplicate CSV columns')
        rows = list(reader)
    if not rows: raise ValueError('empty CSV')
    seen = {k: {} for k in ('candidate_id', 'offer_id', 'profile', 'offer', 'profile_window', 'offer_window')}
    splits = {s: [] for s in ('train','val','test')}; pairs = set()
    for r in rows:
        if None in r or any(not isinstance(r.get(k), str) for k in fields):
            raise ValueError('malformed CSV row')
        for k in ('candidate_id', 'offer_id'):
            r[k] = canonical(r[k])
        s = r['split']
        if s not in splits or r['label'] not in ('0','1') or any(not canonical(r[k]) for k in ('candidate_id','offer_id','profile','offer')): raise ValueError('invalid row')
        pair = (r['candidate_id'],r['offer_id'])
        if pair in pairs: raise ValueError('duplicate pair')
        pairs.add(pair)
        for k, index in seen.items():
            base = k.removesuffix('_window')
            v = canonical(text_window(base, r[base]) if k.endswith('_window') else r[base])
            if not v: raise ValueError(f'empty effective input: {k}')
            digest = hashlib.sha256(v.encode()).hexdigest()
            if digest in index and index[digest] != s: raise ValueError(f'cross-split leakage: {k}')
            index[digest] = s
        splits[s].append(r)
    for s, rs in splits.items():
        if len(rs) < 20 or len({r['label'] for r in rs}) != 2: raise ValueError(f'{s}: at least 20 rows and both classes required; this minimum does not establish statistical adequacy')
    return splits


def features(rows, vectors, embed=None):
    p = [text_window('profile', r['profile']) for r in rows]; o = [text_window('offer', r['offer']) for r in rows]
    cols = []
    for v in vectors:
        cols.append(np.asarray(v.transform(p).multiply(v.transform(o)).sum(axis=1)).ravel())
    c = [compare(a,b)['score'] for a,b in zip(p,o)]
    cols.extend([np.array([0 if x is None else x for x in c]), np.array([x is None for x in c], dtype=float)])
    if embed is not None:
        # Optional frozen local multilingual encoder: never fetch models implicitly.
        cols.append(embed.similarities(p, o))
    return np.column_stack(cols)


def metrics(y,s,probability=False,rows=None):
    out = {'AP':float(average_precision_score(y,s)), 'ROC_AUC':float(roc_auc_score(y,s)), 'n':len(y), 'positives':int(y.sum())}
    if probability: out['brier_relevance'] = float(brier_score_loss(y,s))
    if rows is not None: out['ranking'] = ranking_metrics(rows, s)
    return out


def main():
    p = argparse.ArgumentParser(); p.add_argument('--dataset', type=Path, required=True); p.add_argument('--output', type=Path, required=True)
    p.add_argument('--provenance', required=True, help='Documented source, license and label methodology'); p.add_argument('--local-encoder', type=Path)
    p.add_argument('--synthetic-diagnostic', action='store_true', help='Allow flagged near duplicates ONLY for explicitly synthetic diagnostics; never promotion evidence')
    p.add_argument('--encoder-manifest', type=Path, help='Approved SHA-256 manifest required for local weights')
    args = p.parse_args(); splits=load(args.dataset)
    from near_duplicate_audit import audit
    duplicate_report = audit(splits)
    if duplicate_report['status'] != 'PASS' and not args.synthetic_diagnostic:
        raise SystemExit('Cross-split near duplicates: benchmark blocked; review provenance and create a new corpus before locking the test split')
    if args.local_encoder and not args.encoder_manifest:
        raise SystemExit('Approved encoder manifest required')
    if args.output.exists(): raise SystemExit('Output already exists; use a new evaluation directory to preserve evidence')
    tr = splits['train']; corpus = [text_window(k, r[k]) for r in tr for k in ('profile','offer')]
    vectors = [TfidfVectorizer(ngram_range=(1,2),sublinear_tf=True,max_features=100000), TfidfVectorizer(analyzer='char',ngram_range=(3,5),max_features=120000,sublinear_tf=True)]
    for v in vectors: v.fit(corpus)
    embed=None
    if args.local_encoder:
        from stageflow_nlp.embeddings import LocalEncoder
        from stageflow_nlp.model_integrity import verify_manifest
        verify_manifest(args.local_encoder, args.encoder_manifest)
        embed=LocalEncoder(args.local_encoder)
    x={}; y={}
    for s in ('train','val'):
        x[s]=features(splits[s],vectors,embed); y[s]=np.array([int(r['label']) for r in splits[s]])
    models={'dummy':DummyClassifier(strategy='prior'), 'logistic':make_pipeline(StandardScaler(),LogisticRegression(max_iter=1000,class_weight='balanced',random_state=42)), 'random_forest':RandomForestClassifier(n_estimators=200,min_samples_leaf=5,class_weight='balanced',random_state=42,n_jobs=2)}
    validation={}; training={}
    for n,m in models.items():
        m.fit(x['train'],y['train']); training[n]=metrics(y['train'],m.predict_proba(x['train'])[:,1],True,rows=tr)
        validation[n]=metrics(y['val'],m.predict_proba(x['val'])[:,1],True,rows=splits['val'])
    validation.update({n:metrics(y['val'],x['val'][:,i],rows=splits['val']) for i,n in enumerate(['word_tfidf','char_tfidf','concept_overlap'])})
    if embed is not None: validation['frozen_encoder']=metrics(y['val'],x['val'][:,-1],rows=splits['val'])
    selected=max(models,key=lambda n:validation[n]['AP'])
    selected_relevance=max(validation,key=lambda n:validation[n]['AP'])
    # Holdout only touched after model selection. No retraining or tuning on test.
    xt=features(splits['test'],vectors,embed); yt=np.array([int(r['label']) for r in splits['test']])
    report={'dataset_sha256':hashlib.sha256(args.dataset.read_bytes()).hexdigest(),'provenance_user_supplied':args.provenance,'selected_trainable_model':selected,'training':training,'validation':validation,'test_selected':metrics(yt,models[selected].predict_proba(xt)[:,1],True,rows=splits['test']),'test_baselines':{n:metrics(yt,xt[:,i],rows=splits['test']) for i,n in enumerate(['word_tfidf','char_tfidf','concept_overlap'])},'encoder':str(args.local_encoder) if args.local_encoder else None,'limitations':['No proof of fairness or absence of overfitting from a single split.','Class-weighted scores are not calibrated probabilities of hiring.','Labels must independently measure relevance, not merely prior hiring decisions.','Near-duplicate and proxy-feature review still required.','Research artifact; no production deployment or automated rejection.']}
    if embed is not None: report['test_baselines']['frozen_encoder'] = metrics(yt,xt[:,-1],rows=splits['test'])
    report['selected_relevance_engine'] = selected_relevance
    report['selected_relevance_validation_AP'] = validation[selected_relevance]['AP']
    report['test_selected_relevance_engine'] = report['test_selected'] if selected_relevance == selected else report['test_baselines'][selected_relevance]
    report['near_duplicate_audit'] = duplicate_report
    report['synthetic_diagnostic'] = args.synthetic_diagnostic
    report['production_promotion'] = False
    report['selection_metric'] = 'validation pooled AP (predeclared); ranking metrics are descriptive'
    report['generalization_diagnostics'] = {n: {'train_minus_val_AP': training[n]['AP']-validation[n]['AP'], 'train_minus_val_ROC_AUC': training[n]['ROC_AUC']-validation[n]['ROC_AUC']} for n in models}
    report['train_validation_ap_gap'] = {n: training[n]['AP']-validation[n]['AP'] for n in models}
    args.output.mkdir(parents=True,exist_ok=False)
    (args.output/'evaluation.json').write_text(json.dumps(report,indent=2,ensure_ascii=False),encoding='utf8')
    joblib.dump({'model':models[selected],'vectorizers':vectors,'encoder_path':str(args.local_encoder) if embed else None},args.output/'research_model.joblib')
    print(json.dumps(report,indent=2))

if __name__=='__main__': main()
