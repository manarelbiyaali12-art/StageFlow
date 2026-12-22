# Smart Match 2.0 — how it works, how it is evaluated, what it cannot do

> Short version: Smart Match 2.0 = the **unchanged v1 rules** (80 points) + **text similarity** between the student's own words and the offer (20 points),
> computed **inside StageFlow** (no external AI service, no data sent anywhere). Every point stays explainable. It never rejects anyone.

## 1. Pipeline

```mermaid
flowchart LR
  subgraph Student
    P[Profile: headline, bio, declared skills]
    CV[Latest CV PDF] -->|PDFBox, 6 pages, 60k chars| T[extracted_text]
  end
  subgraph Offers["Open offers (≤ 300, cached 5 min)"]
    O[title ×2, summary, description, missions, requirements, tagged skills]
  end
  P --> N[Normalize: lower case, no accents, punctuation → space]
  T --> N
  O --> N
  N --> D[Skill dictionary: names + 124 aliases, longest match → canonical term]
  D --> F[Filter: stop words EN/FR, numbers, sensitive words, platform words, student's own name]
  F --> V[TF-IDF vectors, idf learned on open offers]
  V --> C[cosine similarity]
  C --> R[percentile among open offers]
  R --> H[Hybrid: rules × 0.8 + 20 × percentile]
  RULES[MatchingEngine v1, unchanged] --> H
  H --> X[MatchResult: score, 7 criteria, shared terms, CV skills to add, offer-text skills]
```

| Step | Class | Notes |
|---|---|---|
| CV text | `student/ResumeTextExtractor` | Apache PDFBox 3.0.8. Status `EXTRACTED`, `EMPTY` (scanned/image PDF), `FAILED` (encrypted/corrupt). Older resumes: `ResumeTextBackfill` job. |
| Normalisation | `matching/text/TextNormalizer` | "Sécurité" → "securite", "Node.js" → "node js", "C++" stays "c++". |
| Synonyms | `matching/text/SkillIndex`, `SkillDictionary` | Catalog names + `skill_aliases` (V6): k8s→Kubernetes, springboot→Spring Boot, "apprentissage automatique"→Machine Learning… Longest phrase wins ("React Native" ≠ "React"). Names that are common words (`Go`, `C`, `.NET`→"net", `R`) are only recognised through aliases ("golang", "langage c", "dotnet"). |
| Vectors | `matching/text/TfIdf` | tf = 1 + ln(count); idf = 1 + ln((1+N)/(1+df)); L2-normalised; cosine = dot product. |
| Corpus | `matching/OfferCorpus` | Rebuilt at most every 5 minutes per instance (derived data). |
| Relative similarity | `matching/SemanticAnalyzer` | Percentile = share of open offers less similar to the student (ties count half). Robust to CV length. |
| Combination | `matching/HybridMatcher` | Pure function, unit-tested. |
| Evaluation | `matching/MatchingEvaluationService` | Admin endpoint, real decisions only. |

## 2. Score

```
skills 55 → 44   domain 10 → 8   level 10 → 8   location 10 → 8   type 10 → 8   availability 5 → 4   text similarity + 20   = 100
text points = 20 × percentile          (percentile ∈ [0,1]; 0 when the offer shares no term with the student)
```
* The breakdown sums to the score, as in v1 (each criterion is shown with `earned / weight`).
* Text can move a score by **at most 20 points** (`HybridMatcherTest.textSimilarityCanMoveTheScoreByAtMostTwentyPoints`).
* When the student has fewer than **15 meaningful words** (no CV text, short bio) or there are fewer than **5 open offers**, text similarity is not used:
  the v1 result is returned unchanged (`engine = rules-v1`) with a note (`NO_PROFILE_TEXT` / `SMALL_CORPUS`) — no hidden penalty.
* Skills found in the CV but not declared in the profile are **suggested, never counted silently**: the student adds them with their level.
* `MATCHING_MODE=rules` (env var) switches every student-facing score back to v1.

### Who sees what
| Audience | Score | Why |
|---|---|---|
| Student (offer page, recommendations, weekly digest) | hybrid-v2 | discovery aid; explanations show their own words |
| Recruiter (candidate drawer, stored `applications.match_score`) | rules-v1 | CV text must not silently influence hiring; rules are published |

## 3. Explanations
The text criterion shows the percentile and the **terms that contribute most** to the cosine (sorted by `w_student(t) × w_offer(t)`), e.g.
*"Closer to your profile than 67 % of open offers. Shared: Docker, Python, team, English, tests."* Skill terms are shown with their catalog name.
The panel also lists "Found in your CV, not yet in your profile" and "Also mentioned in the offer text" (skills written in the description but not tagged).

## 4. Fairness measures (what is done, and what is not)
Done:
* No sensitive attribute is collected or used (gender, age, photo, nationality, religion, marital status). University prestige is not a criterion.
* Before any similarity, a list of sensitive words (EN/FR: gender, age, "ans", marital status, nationality, religion, pregnancy, disability, "photo"…) and **all numbers**
  (ages, years, phone numbers) are removed, so a CV and an offer cannot become "closer" by sharing such a word. The student's own name is removed too.
* Platform words ("stageflow", "fictional", "demo", "generated") are removed: otherwise the demo labels made every demo CV similar to every demo offer
  (found while testing, fixed, covered by a unit test).
* Recruiters see the rules-only score; final decisions are always human.

Not done / limits:
* The sensitive-word list is **not exhaustive** (e.g. names of cities or schools can correlate with origin). Location is an explicit, visible criterion; schools are not.
* Group fairness **cannot be measured**: StageFlow deliberately collects no sensitive attributes. Measuring it would require a consented, separate audit dataset.
* Text similarity favours students who write more and in the offer's vocabulary; the percentile reduces (does not remove) the length effect, and the 20-point cap bounds it.

## 5. Evaluation — honest status
**What was measured (automated tests, reproducible):**
| Property | Test |
|---|---|
| Synonyms: a CV saying "k8s" matches an offer saying "Kubernetes" | `TextAndSkillIndexTest`, `SmartMatchIntegrationTest` |
| French/English skill phrases, longest match, ambiguous names | `TextAndSkillIndexTest` |
| Sensitive words and numbers never contribute | `TextAndSkillIndexTest.contentTokensDropStopWordsNumbersAndSensitiveWords` |
| Rare terms weigh more; repetition is sub-linear | `TfIdfTest` |
| Weights 44/8/8/8/8/4/20, breakdown = score, text effect ≤ 20 points, rules result unchanged without text | `HybridMatcherTest` |
| A DevOps CV ranks a DevOps offer above a marketing offer (percentile) | `SmartMatchIntegrationTest` |
| Recruiters receive `rules-v1` with 6 criteria | `SmartMatchIntegrationTest`, `e2e/tests/smart-match.spec.ts` |
| PDF text layer, scanned PDF (EMPTY), corrupt file (FAILED) | `ResumeTextExtractorTest` |
| AUC maths (perfect = 1, no signal = 0.5) and refusal below 20/20 decisions | `SemanticAndEvaluationTest` |

**What was NOT measured:** whether hybrid-v2 predicts real hiring outcomes better than rules-v1. There is no real data yet (the demo dataset is fictional:
8 decided applications, 6 positive / 2 negative → `INSUFFICIENT_DATA`). No accuracy, precision or AUC figure is claimed anywhere.

**How to evaluate it with real data (protocol):**
1. Keep `MATCHING_MODE=hybrid` for students; recruiters keep seeing rules-v1 (so their decisions are not anchored on the text score).
2. After enough decisions (≥ 20 positives and ≥ 20 negatives per period), read `/api/v1/admin/matching/evaluation` (AUC of the stored rules-v1 score, per-band shortlist rates).
3. To compare v1 vs v2 offline, recompute both scores **as of the submission date** for decided applications (profile snapshots would be needed to avoid leakage —
   not implemented: the profile may have changed since).
4. Report AUC with a confidence interval (bootstrap) and per-band rates; never tune weights on the same data you report.

## 6. Alternatives considered (ADR-025)
| | Local TF-IDF (chosen) | Spring AI + embedding API (e.g. hosted embeddings) | Python microservice (sentence-transformers, FastAPI) |
|---|---|---|---|
| Runs without external service | ✔ | ✘ unless a local model server (Ollama…) is added | ✔ |
| Personal data (CV) leaves the server | never | yes, to the provider (GDPR/consent, DPA needed) | no |
| Infrastructure | none | API keys, quotas, costs, latency | 2nd runtime + image (~1–2 GB), API contract, health checks, CI |
| Explanations | exact shared terms | none (dense vectors) | none (dense vectors) |
| Understands paraphrases ("frontend" ≈ "user interface") | only via the alias table | ✔ | ✔ |
| Testability | deterministic unit tests | needs mocks / recorded vectors | integration tests across services |
| Fit for a student portfolio project | high (understandable maths) | medium | medium (more DevOps) |
**When to move to embeddings:** once real outcome data shows the lexical model misses relevant offers. The swap point is `SemanticAnalyzer` (replace the vectoriser,
keep the percentile + 20-point cap + explanations of skills). A local model keeps CVs on the server.

## 7. Known limits
* Scanned CVs (image only) give no text: OCR (e.g. Tesseract) is out of scope; the UI shows "No text found (scanned PDF?)".
* Lexical model: no understanding of meaning beyond the alias table (124 aliases, EN/FR; Arabic CV text is normalised but has no Arabic aliases yet).
* Per-instance caches (dictionary 10 min, corpus 5 min): a new offer or alias appears in text similarity within minutes, not instantly.
* Explanations are generated in English (the UI says so in FR/AR).
* The percentile is relative: on a very small corpus, weak overlaps can rank high (the minimum corpus of 5 offers limits this).
