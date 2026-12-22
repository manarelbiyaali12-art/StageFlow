import importlib.util, tempfile, unittest, os, stat
from pathlib import Path
spec=importlib.util.spec_from_file_location('rotate',Path(__file__).with_name('rotate-mfa.py'));m=importlib.util.module_from_spec(spec);spec.loader.exec_module(m)
class Rotation(unittest.TestCase):
    def test_rotation_preserves_other_account(self):
        with tempfile.TemporaryDirectory() as d:
            p=Path(d)/'secret';p.write_text('a@example.test '+'A'*32+'\nb@example.test '+'B'*32+'\n');p.chmod(0o600)
            self.assertEqual(m.rotate(p,'A@example.test',key='C'*32),'C'*32);self.assertIn('b@example.test '+'B'*32,p.read_text());self.assertEqual(stat.S_IMODE(p.stat().st_mode),0o600)
    def test_fail_closed_unknown_and_duplicates(self):
        with tempfile.TemporaryDirectory() as d:
            p=Path(d)/'secret';text='a@example.test '+'A'*32+'\n';p.write_text(text);p.chmod(0o600)
            with self.assertRaises(ValueError):m.rotate(p,'b@example.test',key='C'*32)
            self.assertEqual(p.read_text(),text);p.write_text(text+text)
            with self.assertRaises(ValueError):m.rotate(p,'a@example.test',key='C'*32)
    def test_public_file_refused(self):
        with tempfile.TemporaryDirectory() as d:
            p=Path(d)/'secret';p.write_text('a@example.test '+'A'*32);p.chmod(0o644)
            with self.assertRaises(ValueError):m.rotate(p,'a@example.test',key='C'*32)
if __name__=='__main__':unittest.main()
