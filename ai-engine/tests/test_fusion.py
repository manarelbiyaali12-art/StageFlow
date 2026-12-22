"""Cross-component contract within private Python service, not Spring/Angular E2E."""
import unittest
import test_service
from test_documents import scanned_pdf, FR
import os

class FusionFlowTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        test_service.ServiceTests.setUpClass.__func__(cls)
    @classmethod
    def tearDownClass(cls):
        test_service.ServiceTests.tearDownClass.__func__(cls)
    post = test_service.ServiceTests.post

    @unittest.skipUnless(os.environ.get('STAGEFLOW_TESSDATA'), 'OCR fixture needs tessdata')
    def test_scanned_cv_to_ranked_offers(self):
        status, cv = self.post('/v1/extract', scanned_pdf(FR), 'application/pdf')
        self.assertEqual(status, 200)
        self.assertEqual(cv['page_methods'], ['ocr'])
        status, matches = self.post('/v1/match', {'profile': cv['text'], 'offers': [
            {'id': 42, 'text': 'Java Spring Boot Docker SQL'},
            {'id': 43, 'text': 'Accounting audit Excel'},
            {'id': 44, 'text': 'Docker'}]})
        self.assertEqual(status, 200)
        a,b,c = matches['results']
        self.assertGreater(a['score'], b['score'])
        self.assertEqual(b['score'], 0)
        self.assertIsNone(c['score'])
        self.assertIn('Docker', a['shared'])

    def test_contradiction_does_not_become_shared(self):
        status, matches = self.post('/v1/match', {'profile':'Java and SQL. I do not know Java. Experienced in Docker.', 'offers':[{'id':1,'text':'Java SQL Docker'}]})
        self.assertEqual(status, 200)
        self.assertEqual(matches['results'][0]['shared'], ['Docker','SQL'])
