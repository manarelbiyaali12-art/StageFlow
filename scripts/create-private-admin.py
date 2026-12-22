#!/usr/bin/env python3
"""Operator-only bootstrap helper: no plaintext password is written or logged."""
import getpass, os, re, sys
from pathlib import Path
import bcrypt
email = input("E-mail administrateur Manar (adresse que vous controlez): ").strip().lower()
if len(email) > 190 or not re.fullmatch(r"[A-Za-z0-9._+%-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}", email):
    sys.exit("Adresse e-mail invalide")
mfa = Path('/mfa/manar.mfa-secrets')
if not mfa.is_file() or mfa.read_text().split()[0] != email:
    sys.exit('Utilisez exactement le meme e-mail que pour la MFA.')
password = getpass.getpass("Nouveau mot de passe administrateur (16 caracteres minimum): ")
if password != getpass.getpass("Confirmer: ") or len(password) < 16 or len(password.encode()) > 72:
    sys.exit("Les mots de passe doivent correspondre (16 caracteres minimum, 72 octets UTF-8 maximum)")
hash = bcrypt.hashpw(password.encode(), bcrypt.gensalt(rounds=12)).decode()
path = Path('/out/.env.private.bootstrap')
fd = os.open(path, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
with os.fdopen(fd, 'w') as f:
    f.write(f"ADMIN_BOOTSTRAP_ENABLED=true\nADMIN_BOOTSTRAP_EMAIL={email}\nADMIN_BOOTSTRAP_BCRYPT='{hash}'\n")
print('Configuration temporaire creee. Ne partagez pas ce fichier.')
