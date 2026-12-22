import unittest, sys, json
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from stageflow_nlp.career_rag import retrieve,advise

DOCS=[{'id':'offer_1','text':'Java Spring backend internship'}, {'id':'offer_2','text':'Finance Excel internship'}]
class RagTests(unittest.TestCase):
    def test_retrieval(self): self.assertEqual([x['id'] for x in retrieve('Java Spring',DOCS)],['offer_1'])
    def test_no_context(self): self.assertEqual(advise('unrelated',DOCS,lambda _: self.fail())['status'],'insufficient-context')
    def test_valid(self):
        def fake(messages):
            self.assertEqual(messages[0]['role'],'system'); self.assertEqual(json.loads(messages[1]['content'])['sources'],DOCS[:1]); return '{"answer":"Review Java","citations":["offer_1"]}'
        self.assertEqual(advise('Java',DOCS,fake)['status'],'draft-unverified')
    def test_fake_source(self): self.assertIsNone(advise('Java',DOCS,lambda _:'{"answer":"x","citations":["offer_2"]}')['answer'])
    def test_invalid_json(self): self.assertIsNone(advise('Java',DOCS,lambda _:'not json')['answer'])
    def test_provider_failure(self):
        def fail(_): raise OSError('offline')
        self.assertIsNone(advise('Java',DOCS,fail)['answer'])
    def test_duplicate_ids(self):
        with self.assertRaises(ValueError): retrieve('Java',DOCS+DOCS)

    def test_bad_document_shapes(self):
        for value in (None, {}, ['string'], [{'id':'x'}], [{'text':'Java'}]):
            with self.subTest(value=value), self.assertRaises(ValueError):
                retrieve('Java', value)

    def test_invalid_k(self):
        for value in (None, True, 0, 6, 1.5, "2"):
            with self.subTest(value=value), self.assertRaises(ValueError):
                retrieve("Java", DOCS, k=value)
