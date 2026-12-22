import csv
import tempfile
import unittest
from pathlib import Path
from ranking_metrics import ranking_metrics
from independent_validation import load


def rows(labels, group='a'):
    return [{'candidate_id': group, 'label': str(y)} for y in labels]

class RankingTests(unittest.TestCase):
    def test_perfect(self):
        r=ranking_metrics(rows([1,0,0]),[3,2,1],ks=(1,3))['metrics']
        self.assertEqual(r['MAP'],1); self.assertEqual(r['recall@1'],1); self.assertAlmostEqual(r['ndcg@1'],1)
        self.assertAlmostEqual(r['precision@3'],1/3)
    def test_ties_not_row_order(self):
        a=ranking_metrics(rows([1,0,0]),[1,1,0],ks=(1,))['metrics']
        b=ranking_metrics(rows([0,1,0]),[1,1,0],ks=(1,))['metrics']
        self.assertEqual(a,b); self.assertEqual(a['recall@1'],.5); self.assertAlmostEqual(a['ndcg@1'],.5)
    def test_macro_and_exclusions(self):
        r=ranking_metrics(rows([1,0])+rows([0,1],'b')+rows([0,0],'c')+rows([1],'d'),[2,1,2,1,2,1,1],ks=(1,))
        self.assertEqual(r['evaluated_groups'],2);self.assertEqual(r['excluded_groups'],2);self.assertEqual(r['metrics']['recall@1'],.5)
    def test_no_eligible_groups(self):
        self.assertIsNone(ranking_metrics(rows([0,0]),[1,0])['metrics'])
    def test_bad_scores(self):
        for scores in ([1], [1,float('nan')], [[1,2]]):
            with self.assertRaises(ValueError): ranking_metrics(rows([0,1]),scores)
    def test_cutoffs(self):
        for ks in ((0,), (1,1), ()):
            with self.assertRaises(ValueError): ranking_metrics(rows([0,1]),[0,1],ks)

class InputTests(unittest.TestCase):
    def test_normalized_duplicate_pair(self):
        with tempfile.TemporaryDirectory() as d:
            p=Path(d)/'x.csv'; p.write_text('candidate_id,offer_id,profile,offer,label,split\nA,X,a,x,1,train\n a ,x,b,y,0,train\n')
            with self.assertRaisesRegex(ValueError,'duplicate pair'): load(p)
    def test_malformed_row(self):
        with tempfile.TemporaryDirectory() as d:
            p=Path(d)/'x.csv';p.write_text('candidate_id,offer_id,profile,offer,label,split\na,b,c,d,1\n')
            with self.assertRaisesRegex(ValueError,'malformed'): load(p)
    def test_cross_split_identifier(self):
        with tempfile.TemporaryDirectory() as d:
            p=Path(d)/'x.csv';p.write_text('candidate_id,offer_id,profile,offer,label,split\nA,x,p,o,1,train\n a ,y,q,z,0,test\n')
            with self.assertRaisesRegex(ValueError,'cross-split leakage: candidate_id'): load(p)

    def test_duplicate_header(self):
        with tempfile.TemporaryDirectory() as d:
            p=Path(d)/'x.csv';p.write_text('candidate_id,offer_id,profile,offer,label,split,label\na,b,c,d,1,train,0\n')
            with self.assertRaisesRegex(ValueError,'duplicate CSV columns'): load(p)
