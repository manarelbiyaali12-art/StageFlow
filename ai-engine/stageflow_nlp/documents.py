"""CV document intelligence: PDF validation, text extraction, bounded OCR fallback, language detection.

Security stance: the file is untrusted. Antivirus scanning (ClamAV) must already have happened in the backend before a file
reaches this module; this module adds structural checks and resource limits but is NOT an antivirus.
Parsing/OCR run in child processes with timeouts and (on Linux) CPU/memory rlimits.
"""
from __future__ import annotations
import os, re, resource, shutil, subprocess, tempfile
from dataclasses import dataclass, field
from pathlib import Path

MAX_BYTES = 5 * 1024 * 1024
MAX_PAGES = 6
MIN_CHARS_PER_PAGE = 40      # below this a page is considered image-only and goes to OCR
OCR_DPI = 200
OCR_TIMEOUT_S = 60
CHILD_CPU_S = 90
CHILD_MEM_BYTES = 1536 * 1024 * 1024


class DocumentRejected(ValueError):
    """Raised with a stable machine-readable code; the message must not echo file content."""
    def __init__(self, code: str):
        super().__init__(code); self.code = code


@dataclass
class DocumentResult:
    text: str
    language: str                       # "fr" | "en" | "ar" | "unknown"
    pages: int
    page_methods: list[str] = field(default_factory=list)   # "text" | "ocr" | "empty"
    warnings: list[str] = field(default_factory=list)


def _limits():
    cpu = min(CHILD_CPU_S, resource.getrlimit(resource.RLIMIT_CPU)[1]) if resource.getrlimit(resource.RLIMIT_CPU)[1] != resource.RLIM_INFINITY else CHILD_CPU_S
    resource.setrlimit(resource.RLIMIT_CPU, (cpu, cpu))
    mem = min(CHILD_MEM_BYTES, resource.getrlimit(resource.RLIMIT_AS)[1]) if resource.getrlimit(resource.RLIMIT_AS)[1] != resource.RLIM_INFINITY else CHILD_MEM_BYTES
    resource.setrlimit(resource.RLIMIT_AS, (mem, mem))


def _run(cmd, timeout, env=None):
    return subprocess.run(cmd, capture_output=True, timeout=timeout, preexec_fn=_limits, env=env, check=False)


def validate_pdf(data: bytes) -> None:
    if not data: raise DocumentRejected("empty-file")
    if len(data) > MAX_BYTES: raise DocumentRejected("file-too-large")
    if not data.startswith(b"%PDF-"): raise DocumentRejected("not-a-pdf")
    if b"%%EOF" not in data[-2048:]: raise DocumentRejected("truncated-pdf")
    # Active content is never needed for a CV. Reject rather than sanitise.
    # Raw PDF name screening across the whole bounded file, not just its edges.
    # PDF names can escape characters as #xx. This is a conservative heuristic,
    # not a parser or replacement for antivirus / process isolation.
    for match in re.finditer(rb"/[^\x00\t\n\f\r ()<>\[\]{}/%]+", data):
        name = re.sub(rb"#([0-9a-fA-F]{2})", lambda m: bytes([int(m[1], 16)]), match.group())
        if name in (b"/JavaScript", b"/JS", b"/Launch", b"/EmbeddedFile", b"/RichMedia"):
            raise DocumentRejected("active-content")


def detect_language(text: str) -> str:
    letters = [c for c in text if c.isalpha()]
    if len(letters) < 20: return "unknown"
    arabic = sum("\u0600" <= c <= "\u06ff" for c in letters) / len(letters)
    if arabic > 0.3: return "ar"
    words = re.findall(r"[a-zàâçéèêëîïôûùüÿœ]+", text.lower())
    fr = sum(w in _FR for w in words); en = sum(w in _EN for w in words)
    if fr == en == 0: return "unknown"
    return "fr" if fr > en else "en"

_FR = {"le","la","les","des","de","du","et","en","un","une","pour","avec","dans","sur","au","aux","je","est","par","ou","mon","ma","stage","formation","expérience","compétences"}
_EN = {"the","and","of","to","in","for","with","on","at","by","is","are","my","experience","skills","education","internship","a","an"}


def _ocr_page(pdf_path: Path, page: int, tessdata: str | None, langs: str, tmp: Path) -> str:
    prefix = tmp / f"p{page}"
    r = _run(["pdftoppm", "-r", str(OCR_DPI), "-f", str(page), "-l", str(page), "-png", "-singlefile", str(pdf_path), str(prefix)], OCR_TIMEOUT_S)
    png = prefix.with_suffix(".png")
    if r.returncode != 0 or not png.exists(): raise DocumentRejected("render-failed")
    env = {**os.environ, **({"TESSDATA_PREFIX": tessdata} if tessdata else {})}
    t = _run(["tesseract", str(png), "stdout", "-l", langs, "--psm", "3"], OCR_TIMEOUT_S, env=env)
    if t.returncode != 0: raise DocumentRejected("ocr-failed")
    return t.stdout.decode("utf8", "replace")


def extract(data: bytes, *, ocr: bool = True, tessdata: str | None = None, langs: str = "fra+eng+ara") -> DocumentResult:
    validate_pdf(data)
    import pdfplumber
    res = DocumentResult(text="", language="unknown", pages=0)
    with tempfile.TemporaryDirectory(prefix="sf-doc-") as d:
        tmp = Path(d); pdf = tmp / "in.pdf"; pdf.write_bytes(data); pdf.chmod(0o600)
        try:
            with pdfplumber.open(pdf) as doc:
                res.pages = len(doc.pages)
                if res.pages == 0: raise DocumentRejected("no-pages")
                if res.pages > MAX_PAGES:
                    res.warnings.append(f"only-first-{MAX_PAGES}-pages-processed")
                parts = []
                for i, page in enumerate(doc.pages[:MAX_PAGES], start=1):
                    txt = (page.extract_text() or "").strip()
                    if len(txt) >= MIN_CHARS_PER_PAGE:
                        parts.append(txt); res.page_methods.append("text"); continue
                    if ocr and shutil.which("tesseract") and shutil.which("pdftoppm"):
                        try:
                            txt = _ocr_page(pdf, i, tessdata, langs, tmp).strip()
                        except subprocess.TimeoutExpired:
                            res.warnings.append(f"ocr-timeout-page-{i}"); txt = ""
                        except DocumentRejected as e:
                            res.warnings.append(f"{e.code}-page-{i}"); txt = ""
                        res.page_methods.append("ocr" if txt else "empty")
                    else:
                        res.page_methods.append("empty")
                        if ocr: res.warnings.append("ocr-unavailable")
                    if txt: parts.append(txt)
        except DocumentRejected: raise
        except Exception:
            raise DocumentRejected("unreadable-pdf") from None
    res.text = "\n\n".join(parts).strip()
    res.language = detect_language(res.text)
    if not res.text: res.warnings.append("no-text-extracted")
    return res
