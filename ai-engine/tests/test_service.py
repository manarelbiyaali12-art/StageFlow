import json
import http.client
import os
import sys
import threading
import unittest
import urllib.request
import urllib.error
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from stageflow_nlp import server
from test_documents import text_pdf, scanned_pdf, FR


class ServiceTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        server.TOKEN = 'test-' + 'a'*40
        cls.srv = server.BoundedServer(('127.0.0.1', 0), server.Handler)
        cls.thread = threading.Thread(target=cls.srv.serve_forever, daemon=True)
        cls.thread.start()
        cls.base = 'http://127.0.0.1:' + str(cls.srv.server_port)

    @classmethod
    def tearDownClass(cls):
        cls.srv.shutdown(); cls.srv.server_close(); cls.thread.join()

    def post(self, path, data, type='application/json', auth=True):
        if not isinstance(data, bytes): data = json.dumps(data).encode()
        headers = {'Content-Type': type}
        if auth: headers['Authorization'] = 'Bearer ' + server.TOKEN
        req = urllib.request.Request(self.base + path, data, headers)
        try:
            with urllib.request.urlopen(req, timeout=48) as res: return res.status, json.load(res)
        except urllib.error.HTTPError as e:
            return e.code, json.load(e)

    def test_authentication(self):
        status, _ = self.post('/v1/match', {}, auth=False)
        self.assertEqual(status, 401)

    def test_batch_multilingual_and_abstention(self):
        status, r = self.post('/v1/match', {'profile': 'Python et analyse de données. Sans Docker.', 'offers': [
            {'id': 1, 'text': 'بايثون وتحليل البيانات'}, {'id': 2, 'text': 'Docker'}, {'id': 3, 'text': 'Excel et comptabilité'}]})
        self.assertEqual(status, 200)
        self.assertEqual(r['engine'], 'python-concepts-v1')
        self.assertAlmostEqual(r['results'][0]['score'], 1)
        self.assertIsNone(r['results'][1]['score'])
        self.assertEqual(r['results'][2]['score'], 0)

    def test_invalid_payload(self):
        for p in ({'profile':'x','offers':[{'id':1,'text':'Java'},{'id':1,'text':'Docker'}]}, {'profile':'x'*65001,'offers':[]}, [], {'profile':'x','offers':[{'id': True,'text':'Java'}]}):
            self.assertEqual(self.post('/v1/match', p)[0], 400)
        self.assertEqual(self.post('/v1/match', b'{bad')[0], 400)
        self.assertEqual(self.post('/v1/match', b'foo', 'text/plain')[0], 415)
        # Send just the oversized Content-Length; server must reject before reading a body.
        c = http.client.HTTPConnection('127.0.0.1', self.srv.server_port, timeout=5)
        c.putrequest('POST', '/v1/extract'); c.putheader('Authorization', 'Bearer ' + server.TOKEN)
        c.putheader('Content-Type', 'application/pdf'); c.putheader('Content-Length', str(5*1024*1024+1)); c.endheaders()
        self.assertEqual(c.getresponse().status, 413); c.close()

    def test_duplicate_headers(self):
        for header, value, expected in [('Authorization','Bearer '+server.TOKEN,401),('Content-Type','application/json',415),('Content-Length','2',400)]:
            c=http.client.HTTPConnection('127.0.0.1',self.srv.server_port,timeout=5)
            try:
                c.putrequest('POST','/v1/match')
                c.putheader('Authorization','Bearer '+server.TOKEN)
                c.putheader('Content-Type','application/json');c.putheader('Content-Length','2')
                c.putheader(header,value);c.endheaders(b'{}')
                self.assertEqual(c.getresponse().status,expected)
            finally: c.close()

    def test_document_isolated(self):
        s, r = self.post('/v1/extract', text_pdf(['Experience with Java and Spring Boot, Docker and SQL databases for an internship']), 'application/pdf')
        self.assertEqual(s, 200)
        self.assertIn('Spring Boot', r['text'])
        self.assertEqual(r['page_methods'], ['text'])
        self.assertEqual(self.post('/v1/extract', b'%PDF-1.7\n/JavaScript\n%%EOF', 'application/pdf')[0], 422)

    @unittest.skipUnless(os.environ.get('STAGEFLOW_TESSDATA'), 'set STAGEFLOW_TESSDATA for OCR')
    def test_scanned_document_over_http(self):
        s, r = self.post('/v1/extract', scanned_pdf(FR), 'application/pdf')
        self.assertEqual(s, 200)
        self.assertEqual(r['page_methods'], ['ocr'])
        self.assertIn('Docker', r['text'])
