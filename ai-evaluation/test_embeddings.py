import tempfile, unittest, sys
from pathlib import Path
import numpy as np
sys.path.insert(0, str(Path(__file__).resolve().parents[1]/'ai-engine'))
from stageflow_nlp.embeddings import LocalEncoder

class EncoderTests(unittest.TestCase):
    def test_local_only_and_cosine(self):
        class Fake:
            def encode(self, texts, **kwargs):
                assert kwargs['normalize_embeddings']
                return np.array([[1.,0.] if x=='java' else [0.,1.] for x in texts])
        def loader(path, **kwargs):
            self.assertTrue(kwargs['local_files_only']); self.assertFalse(kwargs['trust_remote_code']); return Fake()
        with tempfile.TemporaryDirectory() as d:
            enc=LocalEncoder(d,loader=loader)
            np.testing.assert_allclose(enc.similarities(['java','java'],['java','python']),[1,0])
            with self.assertRaises(ValueError): enc.similarities(['java'],[])
    def test_missing_model_fails_closed(self):
        with tempfile.TemporaryDirectory() as d:
            with self.assertRaises(FileNotFoundError): LocalEncoder(Path(d)/'missing')
