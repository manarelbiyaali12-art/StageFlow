import unittest
from pathlib import Path
from independent_validation import load
from near_duplicate_audit import audit
from quarantine_synthetic_duplicates import quarantine

class TestQuarantine(unittest.TestCase):
    def test_both_endpoints_and_preserved_labels(self):
        root=Path(__file__).parent
        original=load(root/'platinum_synthetic_corpus.csv')
        before,rows=quarantine(original)
        self.assertEqual(before['finding_count'],8)
        self.assertEqual(len(rows),560)
        expected={(r['candidate_id'],r['offer_id']):r for rs in original.values() for r in rs}
        for row in rows:self.assertEqual(row,expected[(row['candidate_id'],row['offer_id'])])
        splits={s:[r for r in rows if r['split']==s] for s in original}
        self.assertEqual(audit(splits)['finding_count'],0)
        self.assertEqual({s:len(v) for s,v in splits.items()},{'train':184,'val':192,'test':184})
