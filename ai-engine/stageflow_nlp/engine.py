"""Deterministic, explainable concept extraction with context (negation / learning), FR-EN-AR.

Not a trained model. Rules are visible in this file; every decision is returned as a Mention with its status.
Known limits are documented in docs/NLP_ENGINE.md.
"""
from __future__ import annotations
import json, math, re, unicodedata
from dataclasses import dataclass, field
from pathlib import Path

def _load(name: str) -> dict:
    return json.loads(Path(__file__).with_name(name).read_text(encoding="utf8"))["concepts"]


_TAX = {**_load("taxonomy.json"), **_load("taxonomy_extended.json")}  # v3 base + non-IT extension
_MARKS = re.compile(r"[\u0300-\u036f]+")
_NON_WORD = re.compile(r"[^\w+#]+", re.UNICODE)
# Clause boundaries: sentence punctuation (incl. Arabic) and contrastive conjunctions, which end a negation scope.
_CLAUSE = re.compile(r"[.;!?\n\u061b\u061f]+|\b(?:but|however|although|mais|cependant|toutefois)\b|\bلكن\b", re.I)

NEGATION = {"no", "not", "never", "without", "none", "lack", "lacking", "cannot", "dont", "ne", "pas", "aucun", "aucune",
            "sans", "jamais", "ni", "لا", "لم", "لن", "ليس", "ليست", "بدون", "دون", "عدم"}
NEG_PHRASES = ("do not", "don t", "does not", "no experience", "pas de", "n ai pas", "ما عندي")
LEARNING_PHRASES = ("learning", "want to learn", "wish to learn", "beginner", "novice", "currently studying", "interested in",
                    "j apprends", "en cours d apprentissage", "debutant", "debutante", "souhaite apprendre", "veux apprendre",
                    "بصدد تعلم", "اتعلم", "مبتدئ", "اريد تعلم", "ارغب في تعلم")


def normalize(text: str) -> str:
    s = unicodedata.normalize("NFKD", (text or "")[:120_000].lower())
    s = _MARKS.sub("", s)
    for a, b in (("أ", "ا"), ("إ", "ا"), ("آ", "ا"), ("ى", "ي"), ("ـ", "")):
        s = s.replace(a, b)
    s = re.sub(r"(?<!\w)\u0648(?=\u0627\u0644)", "", s)  # Arabic conjunction attached to the article: "والتحليل" -> "التحليل"
    return _NON_WORD.sub(" ", s).strip()


_ALIASES = {c: sorted({normalize(a) for a in al}, key=lambda x: (-len(x), x)) for c, al in _TAX.items()}
# Split an attached Arabic conjunction only before known skill aliases; do not strip arbitrary initial waw.
_AR_ALIASES = sorted({a for al in _ALIASES.values() for a in al if re.match(r"[\u0600-\u06ff]", a)}, key=lambda x: (-len(x), x))
_AR_CONJUNCTION = re.compile(r"(?<!\w)و(?=(?:" + "|".join(re.escape(a) for a in _AR_ALIASES) + r")(?!\w))")

# Index aliases by the first normalized token. This avoids scanning the whole taxonomy
# with a regular expression for each clause while preserving overlapping mentions.
_ALIAS_INDEX = {}
for _concept, _aliases in _ALIASES.items():
    for _alias in _aliases:
        if _alias:
            _parts = tuple(_alias.split())
            _ALIAS_INDEX.setdefault(_parts[0], []).append((_concept, _alias, _parts))

def _find_mentions(padded):
    tokens = list(re.finditer(r'[^ ]+', padded))
    words = tuple(t.group() for t in tokens)
    for i, word in enumerate(words):
        for concept, alias, parts in _ALIAS_INDEX.get(word, ()):
            end = i + len(parts)
            if words[i:end] == parts:
                yield (concept, alias, tokens[i].start(), tokens[end-1].end())


@dataclass(frozen=True)
class Mention:
    concept: str
    status: str  # "claimed" | "negated" | "learning"
    clause: str


@dataclass
class Analysis:
    mentions: list[Mention] = field(default_factory=list)

    def claimed(self) -> set[str]:
        """Concepts stated as possessed/required. Negated and learning mentions are excluded."""
        # Contradictory unstructured evidence is not a verified skill. Explicit declarations
        # from the structured profile are handled separately by the application.
        excluded = {m.concept for m in self.mentions if m.status != "claimed"}
        return {m.concept for m in self.mentions if m.status == "claimed"} - excluded


def _cue(text: str) -> str | None:
    padded = " " + text + " "
    if any(f" {p} " in padded for p in NEG_PHRASES) or any(t in NEGATION for t in text.split()):
        return "negated"
    if any(f" {p} " in padded for p in LEARNING_PHRASES):
        return "learning"
    if re.search(r"\b(?:experienced|advanced|proficient|expert|master|know|maitrise|avance|confirme|experimente)\b", text):
        return "claimed"
    return None


def analyse(text: str) -> Analysis:
    out = Analysis()
    # "not only X but also Y" is additive, not negative.
    text = re.sub(r"\bnot only\b|\bnon seulement\b", "", (text or "")[:120_000], flags=re.I)
    for raw in _CLAUSE.split(text):
        inherited = "claimed"
        for part in re.split(r"[,،]+", raw):
            clause = _AR_CONJUNCTION.sub("و ", normalize(part))
            if not clause:
                continue
            padded = " " + clause + " "
            found = list(_find_mentions(padded))
            # Prefer longer aliases of the same concept; preserve distinct mentions.
            found.sort(key=lambda x: (x[2], -(x[3]-x[2]), x[0]))
            unique = []
            for hit in found:
                if not any(hit[0] == x[0] and hit[2] >= x[2] and hit[3] <= x[3] for x in unique):
                    unique.append(hit)
            masked = list(padded)
            for _, _, start, end in unique:
                masked[start:end] = " " * (end-start)
            masked = "".join(masked)
            # A trailing level, e.g. Java: beginner, applies to this segment only.
            level = _cue(normalize(masked)) if len(unique) == 1 and ":" in part else None
            previous_end = 0
            for concept, _, start, end in unique:
                cue = _cue(normalize(masked[previous_end:start]))
                if cue is not None:
                    inherited = cue
                status = level or inherited
                out.mentions.append(Mention(concept, status, part.strip()))
                previous_end = end
            # Explicit level annotations are independent across comma-delimited entries.
            if level is not None:
                inherited = "claimed"
            elif not unique:
                inherited = _cue(clause) or inherited
    return out


def compare(profile_text: str, offer_text: str) -> dict:
    """Cosine on binary vectors of *claimed* concepts. score=None means abstention (insufficient evidence)."""
    p, o = analyse(profile_text), analyse(offer_text)
    pc, oc = p.claimed(), o.claimed()
    shared = sorted(pc & oc)
    score = None if len(pc) < 2 or len(oc) < 2 else len(shared) / math.sqrt(len(pc) * len(oc))
    return {"score": score, "shared": shared, "profile_concepts": sorted(pc), "offer_concepts": sorted(oc),
            "excluded": [{"concept": m.concept, "status": m.status} for m in p.mentions + o.mentions if m.status != "claimed"],
            "disclaimer": "Rule-based concept overlap; not a hiring probability."}
