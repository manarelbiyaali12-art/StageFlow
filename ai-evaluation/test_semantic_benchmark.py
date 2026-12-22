import unittest
import numpy as np
from semantic_benchmark import pair_scores
class FakeEncoder:
    def encode(self, texts, **kwargs):
        return np.array([[1.,0.] if t=='Python' else [0.,1.] for t in texts])
class TestSemanticMath(unittest.TestCase):
    def test_scores_and_batch_order(self):
        rows=[{'profile':'Python','offer':'Python'},{'profile':'Python','offer':'Java'},{'profile':'Java','offer':'Java'}]
        np.testing.assert_array_equal(pair_scores(FakeEncoder(),rows,2),[1,0,1])
    def test_invalid_shape(self):
        class Broken:
            def encode(self,texts,**kwargs):return np.zeros((1,3))
        with self.assertRaises(ValueError): pair_scores(Broken(),[{'profile':'a','offer':'b'}]*2)
