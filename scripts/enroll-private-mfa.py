#!/usr/bin/env python3
"""Interactive local operator enrollment; never distribute generated file."""
import base64, getpass, hashlib, hmac, os, re, secrets, struct, sys, time
from pathlib import Path

def code(key, step):
    digest = hmac.new(key, struct.pack('>Q', step), hashlib.sha1).digest()
    offset = digest[-1] & 15
    return f"{(int.from_bytes(digest[offset:offset+4], 'big') & 0x7fffffff) % 1000000:06d}"

def main():
    path = Path('/out/manar.mfa-secrets')
    if path.exists(): sys.exit('MFA file exists. Refusing to replace it.')
    email = input('E-mail administrateur Manar (identique au compte): ').strip().lower()
    if len(email) > 190 or not re.fullmatch(r'[A-Za-z0-9._+%-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}', email): sys.exit('Adresse invalide')
    key = secrets.token_bytes(20)
    print('Ajoutez un compte StageFlow Manar dans votre application TOTP: SHA1, 6 chiffres, 30 secondes.')
    print('Cle de configuration (privee, ne pas partager):', base64.b32encode(key).decode())
    for _ in range(3):
        otp = getpass.getpass('Code de confirmation: ').strip()
        step = int(time.time()) // 30
        if any(hmac.compare_digest(otp, code(key, step + i)) for i in (-1,0,1)):
            fd = os.open(path, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
            with os.fdopen(fd, 'w') as f: f.write(f'{email} {base64.b32encode(key).decode()}\n')
            try: os.chown(path, 10001, 10001)
            except OSError: pass  # Windows bind mount ownership is managed by Docker Desktop.
            print('MFA configuree. Fermez ce terminal apres le demarrage; ne partagez pas la cle.')
            return
        print('Code invalide. Reessayez avec le code courant.')
    sys.exit('Enrolement annule; aucun fichier cree.')
if __name__ == '__main__': main()
