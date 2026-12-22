import unittest
from near_duplicate_audit import audit

def row(i,p,o): return {'candidate_id':i,'offer_id':i,'profile':p,'offer':o}
class AuditTest(unittest.TestCase):
    def test_detects_cross_split_near_duplicate(self):
        t='Java Spring Boot Docker MySQL Angular software engineering portfolio distributed systems testing development'
        r=audit({'train':[row('a',t,'frontend role')],'val':[row('b',t+'!', 'accountant role')],'test':[]})
        self.assertEqual(r['status'],'FAIL'); self.assertEqual(r['findings'][0]['field'],'profile')
    def test_distinct(self):
        self.assertEqual(audit({'train':[row('a','java','angular')],'val':[row('b','python','finance')]})['status'],'PASS')
    def test_same_split_not_cross_leakage(self):
        self.assertEqual(audit({'train':[row('a','same text','same offer'),row('b','same text','same offer')],'test':[]})['finding_count'],0)
    def test_invalid_threshold(self):
        with self.assertRaises(ValueError): audit({},0)
    def test_budget(self):
        with self.assertRaises(ValueError): audit({'train':[row('a','java','angular')]},max_documents=0)
