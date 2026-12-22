import csv, tempfile, unittest
from pathlib import Path
from independent_validation import load

class LeakageTests(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory(); self.addCleanup(self.temp.cleanup)
        self.path=Path(self.temp.name)/'data.csv'
        self.rows=[dict(candidate_id=f'c-{s}-{i}',offer_id=f'o-{s}-{i}',profile=f'Profile {s} {i}',offer=f'Offer {s} {i}',label=str(i%2),split=s) for s in ('train','val','test') for i in range(20)]
    def write(self):
        with self.path.open('w',encoding='utf8',newline='') as f:
            w=csv.DictWriter(f,fieldnames=self.rows[0]); w.writeheader();w.writerows(self.rows)
    def test_clean(self):
        self.write();self.assertEqual(len(load(self.path)['test']),20)
    def test_unicode_equivalent_ids(self):
        self.rows[20]['candidate_id']='Ｃ-TRAIN-0';self.write()
        with self.assertRaisesRegex(ValueError,'cross-split leakage: candidate_id'):load(self.path)
    def test_duplicate_effective_profile(self):
        self.rows[0]['profile']='a'*65000+' train';self.rows[20]['profile']='a'*65000+' val';self.write()
        with self.assertRaisesRegex(ValueError,'cross-split leakage: profile_window'):load(self.path)
    def test_duplicate_effective_offer(self):
        self.rows[0]['offer']='a'*10000+' train';self.rows[40]['offer']='a'*10000+' test';self.write()
        with self.assertRaisesRegex(ValueError,'cross-split leakage: offer_window'):load(self.path)
    def test_canonical_duplicate_pair(self):
        self.rows[1]['candidate_id']=' C-TRAIN-0 ';self.rows[1]['offer_id']='O-TRAIN-0';self.write()
        with self.assertRaisesRegex(ValueError,'duplicate pair'):load(self.path)
    def test_empty_effective_input(self):
        self.rows[0]['offer']=' '*10000+' real text';self.write()
        with self.assertRaisesRegex(ValueError,'empty effective input'):load(self.path)

    def test_blank_profile_window(self):
        self.rows[0]['profile']='\u3000'*65000+'suffix';self.write()
        with self.assertRaisesRegex(ValueError,'empty effective input: profile_window'):load(self.path)
