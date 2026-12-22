"""Macro candidate-level retrieval metrics with tie-aware expected top-k relevance.
Only judged offers in a labelled corpus are ranked; no claim about full-catalog recall.
"""
from collections import defaultdict
import numpy as np
from sklearn.metrics import average_precision_score, ndcg_score


def ranking_metrics(rows, scores, ks=(1, 5, 10)):
    scores = np.asarray(scores, dtype=float)
    if scores.shape != (len(rows),) or not np.isfinite(scores).all():
        raise ValueError('invalid score vector')
    if not ks or any(type(k) is not int or k < 1 for k in ks) or len(set(ks)) != len(ks):
        raise ValueError('invalid cutoffs')
    groups = defaultdict(list)
    for row, score in zip(rows, scores):
        if str(row['label']) not in ('0', '1'):
            raise ValueError('non-binary relevance label')
        groups[row['candidate_id']].append((int(row['label']), float(score)))
    summaries = []
    for pairs in groups.values():
        y, s = np.array(pairs).T
        positives = int(y.sum())
        # Singletons and all-negative groups cannot meaningfully assess retrieval.
        if len(y) < 2 or not positives:
            continue
        order = np.argsort(-s, kind='stable')
        y, s = y[order], s[order]
        rec = {'MAP': float(average_precision_score(y, s))}
        for k in ks:
            cutoff = min(k, len(y))
            hits = 0.0
            start = 0
            while start < cutoff:
                end = start + 1
                while end < len(y) and s[end] == s[start]:
                    end += 1
                hits += float(y[start:end].sum()) * min(end-start, cutoff-start) / (end-start)
                start = end
            rec[f'precision@{k}'] = hits / cutoff
            rec[f'recall@{k}'] = hits / positives
            rec[f'ndcg@{k}'] = float(ndcg_score([y], [s], k=cutoff, ignore_ties=False))
        summaries.append(rec)
    return {'candidate_groups': len(groups), 'evaluated_groups': len(summaries),
            'excluded_groups': len(groups)-len(summaries),
            'scope': 'macro over candidates with >=2 judged offers and >=1 relevant offer; ties averaged; precision denominator min(k, judged offers)',
            'metrics': {key: float(np.mean([r[key] for r in summaries])) for key in summaries[0]} if summaries else None}
