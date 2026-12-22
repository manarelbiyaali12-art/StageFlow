# NLP engine (ai-engine/) — status: experimental, rule-based

What it is: a Python port of the concepts-v3 taxonomy (38 concepts, aliases extracted verbatim from `ConceptMatcher.java`) plus clause-level context:
negation (EN/FR/AR cues) and "learning / beginner" cues. Negated or learning mentions are excluded from the claimed-skill vector and returned
in `excluded`, so the explanation shows why. It is NOT a trained or neural model, and a score is NOT a hiring probability.

Run: `python3 -m unittest discover -s ai-engine/tests -v` (10 tests) and `python3 ai-evaluation/evaluate_nlp.py` (needs numpy, scikit-learn).

Result on the 30 synthetic pairs (`deliverables/validation/rc3/python_nlp_benchmark.json`): C27/C28 no longer produce false positives, they now abstain
(coverage 28 -> 26 of 30). AP/AUC of 1.0 on the 26 scored pairs is NOT evidence of quality: the fixture is tiny, hand-written, and the rules were
written after seeing C27/C28.

Known limits: concepts limited to the 38 of the taxonomy (non-IT domains not yet covered); no OCR/PDF here; negation by cue words, not parsing
("not only Java but also SQL" is mishandled); offer-side "nice to have" vs "required" is not distinguished; Java backend is unchanged and
still runs concepts-v3, integration through an authenticated internal API is not written.

## Document intelligence (`stageflow_nlp/documents.py`) — added in this branch
PDF structural validation (magic bytes, size 5 MB, truncated file, active content `/JavaScript` `/Launch` `/EmbeddedFile` rejected), text extraction with
pdfplumber, per-page OCR fallback (Tesseract via `pdftoppm`, 200 dpi) when a page has < 40 characters, language detection (fr/en/ar, heuristic),
page cap (6), child processes with timeouts and CPU/memory rlimits. Rejections carry a stable code and never echo file content.
This is NOT an antivirus: ClamAV in the backend must run first (not validated here, no ClamAV available in this environment).

Tests: `STAGEFLOW_TESSDATA=/path/to/tessdata python3 -m unittest discover -s ai-engine/tests -v` (19 tests, all pass here). OCR tests need `fra`/`eng`
traineddata (not redistributed; download from tesseract-ocr/tessdata_fast) and skip otherwise.
Not tested: Arabic scans (no Arabic text renderer available here), real-world scanned CVs (photos, skew, tables, two columns), handwritten CVs,
password-protected PDFs, extraction of structured sections (education, experience, certifications, dates), Windows hosts (`resource` is Linux/macOS only).
