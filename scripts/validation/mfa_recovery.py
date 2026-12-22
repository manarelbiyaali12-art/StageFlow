#!/usr/bin/env python3
"""Linux/WSL operator-assisted TOTP recovery. No remote recovery endpoint, no bypass.
Run only with backend stopped, after documented identity verification by two operators.
The entire secret file remains private; secrets are never logged or passed as arguments.
"""
import argparse
import base64
import fcntl
import getpass
import hashlib
import hmac
import os
from pathlib import Path
import re
import secrets
import stat
import struct
import sys
import tempfile
import time

EMAIL = re.compile(r'[^\s@]+@[^\s@]+')
KEY = re.compile(r'[A-Z2-7]{32}')


def parse(text):
    result = {}
    for line in text.splitlines():
        if not line.strip() or line.lstrip().startswith('#'):
            continue
        parts = line.split()
        if len(parts) != 2 or not EMAIL.fullmatch(parts[0]) or not KEY.fullmatch(parts[1]):
            raise ValueError('Invalid private MFA file')
        address = parts[0].lower()
        if address in result:
            raise ValueError('Duplicate account in private MFA file')
        result[address] = parts[1]
    return result


def code(key, step):
    digest = hmac.new(base64.b32decode(key), struct.pack('>Q', step), hashlib.sha1).digest()
    offset = digest[-1] & 15
    return f'{(struct.unpack_from(">I", digest, offset)[0] & 0x7fffffff) % 1000000:06d}'


def matches(key, submitted, now):
    if not re.fullmatch(r'[0-9]{6}', submitted):
        return False
    step = int(now) // 30
    return any(hmac.compare_digest(code(key, s), submitted) for s in range(max(0, step-1), step+2))


def replace_credential(path, address, key, expected_key=None):
    """Atomic rotation with compare-and-swap; preserve UID/GID and private file mode.
    Directory must be controlled by the authorized operator. No backup of old secrets.
    """
    if not EMAIL.fullmatch(address) or not KEY.fullmatch(key):
        raise ValueError('Invalid credential')
    path = Path(path)
    parent = path.parent
    if parent.is_symlink() or stat.S_IMODE(parent.stat().st_mode) & 0o022:
        raise ValueError('Private directory must not be symlink or group/world writable')
    lock = os.open(parent / '.stageflow-mfa.lock', os.O_CREAT | os.O_RDWR | os.O_NOFOLLOW, 0o600)
    try:
        fcntl.flock(lock, fcntl.LOCK_EX)
        fd = os.open(path, os.O_RDONLY | os.O_NOFOLLOW | os.O_NONBLOCK)
        with os.fdopen(fd, 'r', encoding='utf-8') as source:
            info = os.fstat(source.fileno())
            if not stat.S_ISREG(info.st_mode) or stat.S_IMODE(info.st_mode) & 0o077 or info.st_nlink != 1:
                raise ValueError('Private file must be regular, single-link, owner-only')
            entries = parse(source.read())
        address = address.lower()
        if address not in entries:
            raise ValueError('Account is not enrolled; recovery does not enroll new accounts')
        if expected_key is not None and not hmac.compare_digest(entries[address], expected_key):
            raise ValueError('Concurrent change; restart procedure')
        if key in entries.values():
            raise ValueError('New secret must be unique')
        entries[address] = key
        tmp = None
        try:
            with tempfile.NamedTemporaryFile(mode='w', encoding='utf-8', dir=parent, prefix='.mfa-', delete=False) as target:
                tmp = target.name
                os.fchown(target.fileno(), info.st_uid, info.st_gid)
                os.fchmod(target.fileno(), stat.S_IMODE(info.st_mode))
                for account, value in sorted(entries.items()):
                    target.write(f'{account} {value}\n')
                target.flush()
                os.fsync(target.fileno())
            os.replace(tmp, path)
            tmp = None
            directory = os.open(parent, os.O_RDONLY | os.O_DIRECTORY)
            try: os.fsync(directory)
            finally: os.close(directory)
        finally:
            if tmp: os.unlink(tmp)
    finally:
        os.close(lock)


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('--file', required=True, type=Path)
    args = p.parse_args()
    if not sys.stdin.isatty() or not sys.stdout.isatty():
        raise SystemExit('Interactive private terminal required')
    if input('Backend stopped on ALL replicas, identity verified by two authorized operators? Type ROTATE: ') != 'ROTATE':
        raise SystemExit('Cancelled')
    address = input('Account email: ').strip().lower()
    # The file is checked again under lock at commit time.
    fd = os.open(args.file, os.O_RDONLY | os.O_NOFOLLOW | os.O_NONBLOCK)
    with os.fdopen(fd, 'r', encoding='utf-8') as f:
        info = os.fstat(f.fileno())
        if not stat.S_ISREG(info.st_mode) or stat.S_IMODE(info.st_mode) & 0o077 or info.st_nlink != 1:
            raise SystemExit('Unsafe private file')
        previous = parse(f.read()).get(address)
    if previous is None: raise SystemExit('Account is not enrolled')
    key = base64.b32encode(secrets.token_bytes(20)).decode()
    print('Enter this NEW setup key in the authorized authenticator. Do not record or share it:')
    print(key)
    print('Issuer StageFlow; SHA1; 6 digits; 30 seconds.')
    if not matches(key, getpass.getpass('New authenticator code: '), time.time()):
        raise SystemExit('Invalid code; no changes made')
    replace_credential(args.file, address, key, expected_key=previous)
    print('Rotated. Recreate all backend containers (bind mount inode changed), then validate old sessions and new login. Close terminal.')

if __name__ == '__main__':
    try: main()
    except (OSError, ValueError): raise SystemExit('Recovery failed: unsafe file, concurrent update or invalid configuration (details suppressed).')
