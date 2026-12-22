import importlib.util
from pathlib import Path
import tempfile
import unittest
spec=importlib.util.spec_from_file_location('audit',Path(__file__).with_name('audit-surefire.py'))
audit=importlib.util.module_from_spec(spec); spec.loader.exec_module(audit)
class SurefireTest(unittest.TestCase):
    def setUp(self):
        t=tempfile.TemporaryDirectory();self.addCleanup(t.cleanup);self.path=Path(t.name)
    def write(self,s): (self.path/'TEST-sample.xml').write_text(s)
    def test_empty_is_blocked(self):
        with self.assertRaises(ValueError): audit.summarize(self.path)
    def test_pass(self):
        self.write('<testsuite tests="1" errors="0" failures="0" skipped="0"><testcase name="ok"/></testsuite>')
        self.assertEqual(audit.summarize(self.path)['tests'],1)
    def test_failed(self):
        self.write('<testsuite tests="2" failures="1"><testcase classname="A" name="bad"><failure>private</failure></testcase><testcase name="ok"/></testsuite>')
        self.assertEqual(audit.summarize(self.path)['failed'],[{'classname':'A','name':'bad','kind':'failure'}])
    def test_all_skipped(self):
        self.write('<testsuite tests="1" skipped="1"><testcase><skipped/></testcase></testsuite>')
        with self.assertRaises(ValueError): audit.summarize(self.path)
    def test_mismatch(self):
        self.write('<testsuite tests="2" failures="1"/>')
        with self.assertRaises(ValueError): audit.summarize(self.path)
