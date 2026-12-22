import csv
import tempfile
import unittest
from pathlib import Path
from independent_validation import load, PROFILE_LIMIT, OFFER_LIMIT

class LeakageTests(unittest.TestCase):
    def setUp(self):
        self.rows = [[f'{split}-c-{i}', f'{split}-o-{i}', f'{split} profile {i}', f'{split} offer {i}', str(i % 2), split] for split in ('train','val','test') for i in range(20)]
    def parse(self):
        with tempfile.TemporaryDirectory() as d:
            p = Path(d)/'data.csv'
            with p.open('w', newline='', encoding='utf8') as f:
                w=csv.writer(f); w.writerow(['candidate_id','offer_id','profile','offer','label','split']); w.writerows(self.rows)
            return load(p)
    def test_valid(self):
        self.assertEqual(len(self.parse()['test']),20)
    def test_unicode_id(self):
        self.rows[0][0]='ＡＢＣ'; self.rows[20][0]='abc'
        with self.assertRaisesRegex(ValueError,'candidate_id'): self.parse()
    def test_unicode_document(self):
        self.rows[0][2]='Cafe\u0301 ＪＡＶＡ'; self.rows[20][2]='CAFÉ java'
        with self.assertRaisesRegex(ValueError,'profile'): self.parse()
    def test_profile_window(self):
        self.rows[0][2]='x'*PROFILE_LIMIT+'a'; self.rows[20][2]='x'*PROFILE_LIMIT+'b'
        with self.assertRaisesRegex(ValueError,'profile_window'): self.parse()
    def test_offer_window(self):
        self.rows[0][3]='x'*OFFER_LIMIT+'a'; self.rows[20][3]='x'*OFFER_LIMIT+'b'
        with self.assertRaisesRegex(ValueError,'offer_window'): self.parse()
    def test_duplicate_pair(self):
        self.rows[1][:2]=self.rows[0][:2]
        with self.assertRaisesRegex(ValueError,'duplicate pair'): self.parse()
    def test_unicode_empty_id(self):
        self.rows[0][0]='\u3000'
        with self.assertRaisesRegex(ValueError,'invalid row'): self.parse()
