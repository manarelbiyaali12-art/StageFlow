#!/usr/bin/env python3
"""Operator-assisted rotation of an existing TOTP credential. Not self-service recovery.
Run offline on a private, POSIX host, after identity verification and during maintenance.
The backend loads the map at boot; restart ALL backend instances to invalidate old MFA versions.
"""
import argparse, base64, os, re, secrets, stat, tempfile
from pathlib import Path

def rotate(path, email, *, key=None):
    path=Path(path)
    if path.is_symlink() or not path.is_file(): raise ValueError('regular private file required')
    meta=path.stat()
    if os.name!='posix' or meta.st_uid!=os.getuid() or stat.S_IMODE(meta.st_mode)&0o077:
        raise ValueError('run as owner of a private POSIX file (0600)')
    if path.parent.stat().st_mode & 0o022: raise ValueError('parent must not be writable by group/others')
    email=email.strip().lower(); lines=path.read_text().splitlines(); seen=set(); found=False
    new_key=key or base64.b32encode(secrets.token_bytes(20)).decode()
    if not re.fullmatch('[A-Z2-7]{32}',new_key): raise ValueError('invalid new key')
    for i,line in enumerate(lines):
        if not line.strip() or line.lstrip().startswith('#'): continue
        fields=line.split()
        if len(fields)!=2 or '@' not in fields[0] or not re.fullmatch('[A-Z2-7]{32}',fields[1]): raise ValueError('invalid source file')
        account=fields[0].lower()
        if account in seen: raise ValueError('duplicate account')
        seen.add(account)
        if account==email:
            if new_key==fields[1]: raise ValueError('new credential must differ')
            lines[i]=f'{fields[0]} {new_key}';found=True
    if not found: raise ValueError('account not enrolled; no changes')
    fd,temp=tempfile.mkstemp(dir=path.parent,prefix='.mfa-rotate-')
    try:
        with os.fdopen(fd,'w') as f:
            f.write('\n'.join(lines)+'\n');f.flush();os.fsync(f.fileno())
        os.replace(temp,path)
    finally:
        if os.path.exists(temp): os.unlink(temp)
    return new_key
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('--file',type=Path,required=True);p.add_argument('--identity-verified',action='store_true');a=p.parse_args()
    if not a.identity_verified: p.error('perform identity verification through approved operator policy first')
    if not os.isatty(0) or not os.isatty(1): p.error('interactive terminal required; never log the secret')
    key=rotate(a.file,input('Verified account email: '));print('New secret (private handover only):',key);print('Recreate/restart every backend container (file bind mounts may retain the old inode). Verify old sessions fail; test login with new authenticator. Keep service private until complete.')
