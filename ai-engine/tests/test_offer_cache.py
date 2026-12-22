import unittest
from stageflow_nlp import server
class OfferCacheTests(unittest.TestCase):
    def test_cache_only_offer(self):
        server.offer_concepts.cache_clear()
        payload={'profile':'Python Java SQL','offers':[{'id':1,'text':'Python SQL'},{'id':2,'text':'Python SQL'}]}
        r=server.match_batch(payload)
        self.assertEqual(r['results'][0]['score'],r['results'][1]['score'])
        self.assertEqual(server.offer_concepts.cache_info().misses,1)
        self.assertEqual(server.offer_concepts.cache_info().hits,1)
        server.match_batch({**payload,'profile':'Angular Docker'})
        self.assertEqual(server.offer_concepts.cache_info().currsize,1)
    def test_immutable_bounded(self):
        server.offer_concepts.cache_clear()
        for i in range(300): server.offer_concepts('Python SQL '+str(i))
        self.assertEqual(server.offer_concepts.cache_info().currsize,256)
        self.assertIsInstance(server.offer_concepts('Java'),frozenset)
    def test_invalid_batch_does_not_pollute_cache(self):
        server.offer_concepts.cache_clear()
        with self.assertRaises(ValueError):
            server.match_batch({'profile':'Python SQL','offers':[{'id':1,'text':'Java SQL'},{'id':1,'text':'Docker SQL'}]})
        self.assertEqual(server.offer_concepts.cache_info().currsize,0)
    def test_invalid_ids(self):
        for i in (0,-1,2**63,True):
            with self.assertRaises(ValueError): server.match_batch({'profile':'Python SQL','offers':[{'id':i,'text':'Python SQL'}]})
