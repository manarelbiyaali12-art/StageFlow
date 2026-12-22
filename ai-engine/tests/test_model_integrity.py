import hashlib, json, tempfile, unittest
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from stageflow_nlp.model_integrity import verify_manifest

class IntegrityTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory(); self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name)/'model'; self.root.mkdir()
        self.weights = self.root/'model.safetensors'; self.weights.write_bytes(b'fixture not actual weights')
        self.manifest = self.root.parent/'approved.json'; self.manifest.write_text(json.dumps({'model.safetensors':hashlib.sha256(self.weights.read_bytes()).hexdigest()}))
    def test_exact(self): self.assertIn('model.safetensors',verify_manifest(self.root,self.manifest))
    def test_tampered(self):
        self.weights.write_bytes(b'changed')
        with self.assertRaises(ValueError): verify_manifest(self.root,self.manifest)
    def test_extra(self):
        (self.root/'config.json').write_text('{}')
        with self.assertRaises(ValueError): verify_manifest(self.root,self.manifest)
    def test_symlink(self):
        (self.root/'link').symlink_to(self.manifest)
        with self.assertRaises(ValueError): verify_manifest(self.root,self.manifest)
    def test_pickle(self):
        (self.root/'bad.pkl').write_bytes(b'fixture')
        with self.assertRaises(ValueError): verify_manifest(self.root,self.manifest)
