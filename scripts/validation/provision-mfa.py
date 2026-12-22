#!/usr/bin/env python3
"""Run locally, never in CI with a real account. Output file and URI are secrets."""
import argparse, base64, getpass, os, re, secrets, sys
from pathlib import Path
from urllib.parse import quote
p=argparse.ArgumentParser();p.add_argument('--file',type=Path,required=True);args=p.parse_args()
email=input('Account email: ').strip().lower()
if not re.fullmatch(r'[^\s@]+@[^\s@]+',email):sys.exit('Invalid email')
secret=base64.b32encode(secrets.token_bytes(20)).decode()
args.file.parent.mkdir(mode=0o700,parents=True,exist_ok=True)
if args.file.exists():sys.exit('File exists. Refusing to overwrite. Operator must merge safely offline.')
fd=os.open(args.file,os.O_WRONLY|os.O_CREAT|os.O_EXCL,0o600)
with os.fdopen(fd,'w') as f:f.write(f'{email} {secret}\n')
print('Open your authenticator manually and enter this setup key. Do not share it:')
print(secret)
print('Issuer: StageFlow; type: time-based; six digits; 30 seconds; SHA1.')
print('Private file created. Close terminal after enrollment. On Linux allow only backend UID 10001 to read it.')
