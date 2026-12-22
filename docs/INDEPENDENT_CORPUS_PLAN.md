# Independent evidence plan — no training completed

Candidate public corpora inspected on 2026-12-12:

- Djinni Recruitment Dataset, Drushchak & Romanyshyn (2024), https://aclanthology.org/2024.unlp-1.2/ — the paper describes anonymized candidate and vacancy records in English and Ukrainian and reports an MIT license. Verify the actual distributed data license, privacy conditions and schema before acquisition. Suitable as a source of texts for human relevance annotation; no verified pair-level relevance labels. Not evidence for FR/AR or internships.
- JTH v1.1, Romero, Millet & Behar (2026), https://github.com/Aunsiels/JTH — pseudonymized French recruitment histories, candidates and vacancies, CC BY-NC 4.0. Academic research only; keep away from commercial training or production artifacts. Historical events are behavioral signals, not objective relevance labels. Do not label every unobserved pair negative.

The container could not download either dataset or model weights. No files or models from them are shipped. Do not infer validation from this shortlist. For the production-target task, use a licensed corpus independently rated by qualified reviewers, covering internship domains, French, Arabic and English. Remove contact details and sensitive fields; do not infer protected traits. Establish a relevance rubric before labeling. Two independent reviewers per pair, adjudicate disagreement, record inter-rater agreement and language/sector distribution. Group by candidate AND vacancy before splitting; reject duplicate/near-duplicate texts and shared entities across splits. Freeze the test set, model and metrics before final evaluation. Do not train on rejected or hired outcomes as if they measure merit. No model-based automatic rejection.

Required CSV (outside Git): candidate_id,offer_id,profile,offer,label,split. `split` is train/val/test. `label` is independently rated relevance (0 or 1), not hiring. The existing `independent_validation.py` checks group and exact normalized text leakage, and trains TF-IDF feature-based models only on train, selects on val, and evaluates test once. Additional near-duplicate and fairness analysis is still required.

## Optional frozen semantic experiment
On a trusted workstation, install `ai-evaluation/requirements.txt` and separately install a compatible `sentence-transformers` release; choose a licensed multilingual encoder from its official model card, obtain weights and pin a revision, verify checksums and store locally outside Git. Example candidate model family (not downloaded or approved): `sentence-transformers/paraphrase-multilingual-MiniLM-L12-v2`. Record actual revision, license, environment, and sequence truncation. Do not send CVs to external APIs. Use an isolated environment and trusted model artifacts only.

```
python ai-evaluation/semantic_benchmark.py --dataset PATH_TO_LABELLED_CSV --encoder PATH_TO_LOCAL_MODEL --encoder-manifest APPROVED_SHA256_JSON --provenance "SOURCE AND LICENSE AND LABEL RUBRIC" --output semantic-evaluation.json
python ai-evaluation/independent_validation.py --dataset PATH_TO_LABELLED_CSV --local-encoder PATH_TO_LOCAL_MODEL --encoder-manifest APPROVED_SHA256_JSON --provenance "SOURCE AND LICENSE AND LABEL RUBRIC" --output research-run-001
```

These are research-only commands. Do not enable semantic ranking in production until independent relevance, uncertainty, fairness, latency and operational rollback gates pass. The two isolated math tests use a fake encoder; they do not demonstrate Sentence Transformers inference.

R3 blocks flagged cross-split near duplicates by default; --synthetic-diagnostic is explicitly research-only. The approved manifest must be a JSON mapping relative file paths to SHA-256 digests, obtained independently from a trusted source. A manifest computed from untrusted downloaded files is not proof of authenticity.
