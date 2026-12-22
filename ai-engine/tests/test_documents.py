import io, os, sys, unittest, tempfile
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from PIL import Image, ImageDraw, ImageFont
from reportlab.lib.pagesizes import A4
from reportlab.pdfgen import canvas
from reportlab.lib.utils import ImageReader
from stageflow_nlp import documents as D
from stageflow_nlp import compare

TESSDATA = os.environ.get("STAGEFLOW_TESSDATA")
FONT = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"


def text_pdf(lines):
    b = io.BytesIO(); c = canvas.Canvas(b, pagesize=A4); y = 800
    for l in lines: c.drawString(60, y, l); y -= 20
    c.save(); return b.getvalue()


def scanned_pdf(lines, pages=1):
    b = io.BytesIO(); c = canvas.Canvas(b, pagesize=A4)
    for _ in range(pages):
        img = Image.new("L", (1240, 1754), 255); d = ImageDraw.Draw(img); f = ImageFont.truetype(FONT, 34); y = 120
        for l in lines: d.text((100, y), l, font=f, fill=0); y += 60
        c.drawImage(ImageReader(img), 0, 0, width=A4[0], height=A4[1]); c.showPage()
    c.save(); return b.getvalue()


FR = ["Stage en génie logiciel", "Compétences : Java, Spring Boot, Docker, SQL", "Formation en ingénierie, projet avec Angular et Git"]


class DocTests(unittest.TestCase):
    def test_text_pdf_no_ocr_needed(self):
        r = D.extract(text_pdf(["Experience with Java and Spring Boot, Docker and SQL databases, built for the internship"]))
        self.assertEqual(r.page_methods, ["text"]); self.assertEqual(r.language, "en")
        self.assertIn("Java", compare(r.text, "Java Spring Boot Docker")["shared"])

    def test_rejections(self):
        for data, code in ((b"", "empty-file"), (b"MZ\x90\x00" + b"0" * 50, "not-a-pdf"),
                           (b"%PDF-1.7\n" + b"0" * 100, "truncated-pdf"),
                           (b"%PDF-" + b"0" * (D.MAX_BYTES + 1), "file-too-large"),
                           (b"%PDF-1.7\n/JavaScript (app.alert(1))\n%%EOF", "active-content")):
            with self.assertRaises(D.DocumentRejected) as cm: D.extract(data)
            self.assertEqual(cm.exception.code, code)

    def test_active_name_in_middle_and_escaped(self):
        for marker in (b'/JS\n', b'/Java#53cript', b'/RichMedia'):
            data=b'%PDF-1.7\n'+b'0'*1100000+b'\n'+marker+b'\n'+b'0'*220000+b'\n%%EOF'
            with self.assertRaises(D.DocumentRejected) as cm: D.validate_pdf(data)
            self.assertEqual(cm.exception.code,'active-content')

    def test_corrupt_pdf_is_rejected_cleanly(self):
        with self.assertRaises(D.DocumentRejected) as cm: D.extract(b"%PDF-1.4\nthis is not a real pdf structure\n%%EOF")
        self.assertEqual(cm.exception.code, "unreadable-pdf")

    @unittest.skipUnless(TESSDATA and (Path(TESSDATA) / "fra.traineddata").exists(), "set STAGEFLOW_TESSDATA to a dir with fra/eng traineddata")
    def test_scanned_french_pdf_uses_ocr(self):
        r = D.extract(scanned_pdf(FR), tessdata=TESSDATA, langs="fra+eng")
        self.assertEqual(r.page_methods, ["ocr"]); self.assertEqual(r.language, "fr")
        self.assertTrue({"Java", "Spring Boot", "Docker", "SQL"} <= {m.concept for m in __import__("stageflow_nlp").analyse(r.text).mentions})

    @unittest.skipUnless(TESSDATA, "needs tessdata")
    def test_page_limit_and_ocr_disabled(self):
        r = D.extract(scanned_pdf(FR, pages=D.MAX_PAGES + 2), ocr=False)
        self.assertEqual(r.pages, D.MAX_PAGES + 2)
        self.assertIn("no-text-extracted", r.warnings)
        self.assertTrue(any(w.startswith("only-first") for w in r.warnings))

    def test_language_detection(self):
        self.assertEqual(D.detect_language("Je suis étudiant en génie logiciel et je cherche un stage avec une équipe"), "fr")
        self.assertEqual(D.detect_language("خبرة في تحليل البيانات وإدارة المشاريع والتسويق الرقمي"), "ar")
        self.assertEqual(D.detect_language("12345"), "unknown")


if __name__ == "__main__":
    unittest.main()
