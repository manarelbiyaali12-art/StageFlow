import base64
import os
from pathlib import Path
import tempfile
import unittest
from mfa_recovery import code, matches, parse, replace_credential

A = base64.b32encode(b'12345678901234567890').decode()
B = base64.b32encode(b'abcdefghijabcdefghij').decode()
C = base64.b32encode(b'01234567890123456789').decode()

class RecoveryTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.path = Path(self.temp.name) / 'test.mfa-secrets'
        self.path.write_text(f'a@example.test {A}\nb@example.test {B}\n')
        self.path.chmod(0o400)
    def test_rfc6238_truncated(self): self.assertEqual(code(A, 59//30), '287082')
    def test_time_window(self):
        self.assertTrue(matches(A, code(A, 100), 3030)); self.assertFalse(matches(A, code(A, 100), 3060))
    def test_malformed_code(self): self.assertFalse(matches(A, '１２３４５６', 3000))
    def test_parse_duplicate(self):
        with self.assertRaises(ValueError): parse(f'a@x {A}\nA@x {B}')
    def test_parse_invalid(self):
        with self.assertRaises(ValueError): parse('a@x INVALID')
    def test_rotation_preserves_other_account(self):
        before = self.path.stat()
        replace_credential(self.path, 'A@example.test', C, A)
        self.assertEqual(parse(self.path.read_text()), {'a@example.test':C,'b@example.test':B})
        after=self.path.stat(); self.assertEqual((after.st_uid,after.st_gid,after.st_mode),(before.st_uid,before.st_gid,before.st_mode))
        self.assertNotEqual(before.st_ino,after.st_ino)
    def test_unknown_not_enrolled(self):
        before=self.path.read_bytes()
        with self.assertRaises(ValueError): replace_credential(self.path,'c@example.test',C)
        self.assertEqual(self.path.read_bytes(),before)
    def test_key_reuse_rejected(self):
        with self.assertRaises(ValueError): replace_credential(self.path,'a@example.test',B,A)
    def test_stale_operator_rejected(self):
        with self.assertRaises(ValueError): replace_credential(self.path,'a@example.test',C,B)
    def test_public_file_rejected(self):
        self.path.chmod(0o644)
        with self.assertRaises(ValueError): replace_credential(self.path,'a@example.test',C,A)
    def test_symlink_rejected(self):
        link=self.path.parent/'link'; link.symlink_to(self.path)
        with self.assertRaises(OSError): replace_credential(link,'a@example.test',C,A)
    def test_hardlink_rejected(self):
        os.link(self.path, self.path.parent/'link')
        with self.assertRaises(ValueError): replace_credential(self.path,'a@example.test',C,A)

if __name__=='__main__': unittest.main()
