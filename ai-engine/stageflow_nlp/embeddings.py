"""Optional frozen local sentence-transformer for research, not hiring or rejection.
No automatic download; the caller supplies licensed, approved local model files.
"""
from pathlib import Path
import numpy as np

class LocalEncoder:
    def __init__(self, model_dir, *, loader=None):
        model_dir = Path(model_dir).resolve(strict=True)
        if not model_dir.is_dir():
            raise ValueError('local model directory required')
        if loader is None:
            from sentence_transformers import SentenceTransformer
            loader = SentenceTransformer
        self.model = loader(str(model_dir), local_files_only=True, trust_remote_code=False, model_kwargs={"use_safetensors": True})

    def similarities(self, profiles, offers):
        if len(profiles) != len(offers):
            raise ValueError('pair count mismatch')
        if not profiles:
            return np.array([], dtype=float)
        # Bound the sequence to a fixed, explicit text prefix. Tokenizer can further truncate.
        a = np.asarray(self.model.encode([x[:65000] for x in profiles], normalize_embeddings=True, show_progress_bar=False))
        b = np.asarray(self.model.encode([x[:10000] for x in offers], normalize_embeddings=True, show_progress_bar=False))
        if a.ndim != 2 or a.shape != b.shape or len(a) != len(profiles) or not np.isfinite(a).all() or not np.isfinite(b).all():
            raise ValueError('invalid encoder output')
        if not np.allclose(np.linalg.norm(a,axis=1),1,atol=1e-3) or not np.allclose(np.linalg.norm(b,axis=1),1,atol=1e-3):
            raise ValueError('non-normalized encoder output')
        return np.clip(np.einsum('ij,ij->i', a,b),-1,1)
