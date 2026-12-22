import subprocess,sys,tempfile,unittest
from pathlib import Path
class PreflightTests(unittest.TestCase):
    def test_flagged_corpus_cannot_train_by_default(self):
        base=Path(__file__).resolve().parent
        with tempfile.TemporaryDirectory() as d:
            out=Path(d)/'results'
            proc=subprocess.run([sys.executable,str(base/'independent_validation.py'),'--dataset',str(base/'platinum_synthetic_corpus.csv'),'--output',str(out),'--provenance','historical synthetic fixture'],capture_output=True,text=True,timeout=30)
            self.assertNotEqual(proc.returncode,0);self.assertIn('near duplicates',proc.stderr);self.assertFalse(out.exists())
