#!/usr/bin/env python3
"""Create a one-time Compose env file; run on the trusted deployment host, never commit it."""
import getpass, os, re, sys
from pathlib import Path
try:
    import bcrypt
except ImportError:
    sys.exit("Install bcrypt in an isolated Python environment: python -m pip install bcrypt")
email = input("Administrator e-mail (mailbox you control): ").strip().lower()
if len(email)>190 or not re.fullmatch(r"[A-Za-z0-9._+%-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}",email):
    sys.exit("Invalid e-mail")
password = getpass.getpass("Strong administrator password: ")
if password != getpass.getpass("Confirm: ") or len(password)<16 or len(password.encode())>72:
    sys.exit("Passwords must match; use 16+ characters and at most 72 UTF-8 bytes.")
hash = bcrypt.hashpw(password.encode(), bcrypt.gensalt(rounds=12)).decode()
path = Path(".env.admin.bootstrap")
fd = os.open(path,os.O_WRONLY|os.O_CREAT|os.O_EXCL,0o600)
with os.fdopen(fd,"w") as file:
    file.write(f"ADMIN_BOOTSTRAP_ENABLED=true\nADMIN_BOOTSTRAP_EMAIL={email}\nADMIN_BOOTSTRAP_BCRYPT='{hash}'\n")
print("Created .env.admin.bootstrap. Do not share or commit it. Remove it and recreate backend after bootstrap.")
