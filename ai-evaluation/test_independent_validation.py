import csv, tempfile, unittest
from pathlib import Path
from independent_validation import load

class TestLeakageGuards(unittest.TestCase):
    def rows(self):
        return [dict(candidate_id=f'{s}-c{i}',offer_id=f'{s}-o{i}',profile=f'{s} candidate {i}',offer=f'{s} offer {i}',label=str(i%2),split=s) for s in ('train','val','test') for i in range(20)]
    def read(self, rows):
        with tempfile.TemporaryDirectory() as tmp:
            path=Path(tmp)/'test.csv'
            with path.open('w',newline='',encoding='utf-8') as f:
                w=csv.DictWriter(f,fieldnames=list(rows[0]));w.writeheader();w.writerows(rows)
            return load(path)
    def test_valid(self): self.assertEqual(len(self.read(self.rows())['test']),20)
    def test_normalized_duplicate_pair(self):
        rows=self.rows(); dup=dict(rows[0]);dup['candidate_id']=' '+dup['candidate_id'].upper();rows.append(dup)
        with self.assertRaisesRegex(ValueError,'duplicate pair'): self.read(rows)
    def test_shared_candidate(self):
        rows=self.rows();rows[20]['candidate_id']=rows[0]['candidate_id'].upper()
        with self.assertRaisesRegex(ValueError,'cross-split leakage: candidate_id'): self.read(rows)
    def test_shared_truncated_text(self):
        rows=self.rows();rows[0]['offer']='a'*10000+'x';rows[20]['offer']='a'*10000+'y'
        with self.assertRaisesRegex(ValueError,'offer_window'): self.read(rows)
    def test_blank_input(self):
        rows=self.rows();rows[0]['profile']=' '
        with self.assertRaisesRegex(ValueError,'invalid row'): self.read(rows)
    def test_small_split(self):
        with self.assertRaisesRegex(ValueError,'at least 20'): self.read(self.rows()[:-1])
